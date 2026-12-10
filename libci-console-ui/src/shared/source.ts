/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { AppError, SkipToken, Source, Subscription } from "@/shared/contract";
import { SKIP } from "@/shared/contract";
import { normalizeError } from "@/shared/http/error";

export * from "@/shared/contract";

type Exec<T> = (signal: AbortSignal | undefined) => Promise<T>;

interface Opts {
  signal?: AbortSignal;
  suppress?: boolean;
  retry?: number;
  retryWhen?: (err: AppError) => boolean;
  timeoutMs?: number;
  sink?: (err: AppError) => void;
}

function withTimeout<T>(p: Promise<T>, ms: number): Promise<T> {
  return new Promise<T>((resolve, reject) => {
    const timer = setTimeout(() => {
      reject({
        code: "TIMEOUT",
        message: "Request timeout",
        domain: "transport",
        severity: "error",
        channel: "notify",
      } satisfies AppError);
    }, ms);
    p.then(
      v => {
        clearTimeout(timer);
        resolve(v);
      },
      e => {
        clearTimeout(timer);
        reject(e);
      },
    );
  });
}

class SourceImpl<T> implements Source<T>, PromiseLike<T> {
  readonly [Symbol.toStringTag] = "Promise";

  constructor(
    private readonly exec: Exec<T>,
    private readonly o: Opts = {},
  ) {}

  map<U>(fn: (data: T) => U): Source<U> {
    return new SourceImpl<U>(sig => this.exec(sig).then(fn), this.o);
  }

  filter(pred: (data: T) => boolean): Source<T> {
    return new SourceImpl<T>(sig => this.exec(sig).then(d => (pred(d) ? d : Promise.reject(SKIP))), this.o);
  }

  tap(fn: (data: T) => void): Source<T> {
    return new SourceImpl<T>(
      sig =>
        this.exec(sig).then(d => {
          fn(d);
          return d;
        }),
      this.o,
    );
  }

  retry(times: number): Source<T> {
    return this.derive({ retry: times });
  }

  retryWhen(pred: (err: AppError) => boolean): Source<T> {
    return this.derive({ retryWhen: pred });
  }

  timeout(ms: number): Source<T> {
    return this.derive({ timeoutMs: ms });
  }

  catchError(fn: (err: AppError) => Source<T> | T | SkipToken): Source<T> {
    return new SourceImpl<T>(
      sig =>
        this.exec(sig).catch((raw: unknown) => {
          if (raw === SKIP) {
            return undefined as T;
          }
          const err = normalizeError(raw);
          const r = fn(err);
          if (r instanceof SourceImpl) {
            return (r as SourceImpl<T>).exec(sig);
          }
          return r as T;
        }),
      this.o,
    );
  }

  suppress(flag: boolean): Source<T> {
    return this.derive({ suppress: flag });
  }

  present(sink: (err: AppError) => void): Source<T> {
    return this.derive({ sink });
  }

  toStore<S>(store: S, setter: (s: S, data: T) => void): Source<T> {
    return this.tap(d => setter(store, d));
  }

  toPromise(): Promise<T> {
    return this.settle();
  }

  subscribe(
    cb:
      | ((data: T) => void)
      | {
          next?: (data: T) => void;
          error?: (err: AppError) => void;
          complete?: () => void;
        },
  ): Subscription {
    const next = typeof cb === "function" ? cb : cb.next;
    const errCb = typeof cb === "function" ? undefined : cb.error;
    const done = typeof cb === "function" ? undefined : cb.complete;
    let settled = false;

    const run = async () => {
      let attempts = 0;
      for (;;) {
        if (settled) {
          return;
        }
        try {
          let p = this.exec(this.o.signal);
          if (this.o.timeoutMs) {
            p = withTimeout(p, this.o.timeoutMs);
          }
          const data = await p;
          if (settled) {
            return;
          }
          settled = true;
          next?.(data);
          done?.();
          return;
        } catch (raw) {
          if (settled) {
            return;
          }
          const err = normalizeError(raw);
          if (raw === SKIP || err.code === "CANCELED") {
            settled = true;
            done?.();
            return;
          }
          const transient = err.domain === "transport";
          const canRetry = attempts < (this.o.retry ?? 0) && (this.o.retryWhen ? this.o.retryWhen(err) : transient);
          if (canRetry) {
            attempts += 1;
            continue;
          }
          if (!this.o.suppress) {
            this.o.sink?.(err);
          }
          settled = true;
          errCb?.(err);
          done?.();
          return;
        }
      }
    };
    void run();

    return {
      unsubscribe: () => {
        settled = true;
      },
    };
  }

  then<TResult1 = T, TResult2 = never>(
    onfulfilled?: ((value: T) => TResult1 | PromiseLike<TResult1>) | null | undefined,
    // oxlint-disable-next-line typescript/no-explicit-any
    onrejected?: ((reason: any) => TResult2 | PromiseLike<TResult2>) | null | undefined,
  ): Promise<TResult1 | TResult2> {
    // Await must go through subscribe: the operator pipeline (retry/timeout/sink/SKIP) lives there, not in exec.
    return this.settle().then(onfulfilled, onrejected);
  }

  catch<TResult = never>(
    // oxlint-disable-next-line typescript/no-explicit-any
    onrejected?: ((reason: any) => TResult | PromiseLike<TResult>) | null | undefined,
  ): Promise<T | TResult> {
    return this.then(undefined, onrejected);
  }

  finally(onfinally?: (() => void) | null | undefined): Promise<T> {
    return this.then(
      v => {
        onfinally?.();
        return v;
      },
      e => {
        onfinally?.();
        throw e;
      },
    );
  }

  private settle(): Promise<T> {
    return new Promise<T>((resolve, reject) => {
      let settled = false;
      this.subscribe({
        next: data => {
          settled = true;
          resolve(data);
        },
        error: err => {
          settled = true;
          reject(err);
        },
        // SKIP / CANCELED emit only complete: settle as undefined so await never hangs.
        complete: () => {
          if (!settled) {
            settled = true;
            resolve(undefined as T);
          }
        },
      });
    });
  }

  private derive(over: Partial<Opts>): SourceImpl<T> {
    return new SourceImpl<T>(this.exec, { ...this.o, ...over });
  }
}

export function fromPromise<T>(p: Promise<T>): Source<T> {
  return new SourceImpl<T>(() => p);
}

export { SourceImpl };
