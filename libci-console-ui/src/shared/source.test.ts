/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { AppError, Source } from "@/shared/contract";
import { SKIP } from "@/shared/contract";
import { describe, expect, it, vi } from "vitest";
import { fromPromise } from "@/shared/source";

function transportErr(): AppError {
  return {
    code: "NET",
    message: "network down",
    domain: "transport",
    severity: "error",
    channel: "notify",
  };
}

function bizErr(): AppError {
  return {
    code: "BIZ",
    message: "bad request",
    domain: "business",
    severity: "error",
    channel: "notify",
  };
}

function failSource<T>(err: AppError): Source<T> {
  return fromPromise<T>(Promise.reject(err) as Promise<T>);
}

// Collects the final result of one subscription; SKIP / CANCELED only emit complete, never next/error.
function runToEnd<T>(source: Source<T>): Promise<{
  value?: T;
  error?: AppError;
  completed: boolean;
}> {
  return new Promise(resolve => {
    let value: T | undefined;
    let err: AppError | undefined;
    source.subscribe({
      next: v => {
        value = v;
      },
      error: e => {
        err = e;
        resolve({ value, error: err, completed: true });
      },
      complete: () => {
        resolve({ value, error: err, completed: true });
      },
    });
  });
}

function rejectThenable(err: AppError, counter: { n: number }) {
  return {
    then(_resolve: (v: number) => void, reject: (e: unknown) => void) {
      counter.n += 1;
      reject(err);
    },
  } as unknown as Promise<number>;
}

function recoverThenable(err: AppError, counter: { n: number }, value: number) {
  return {
    then(resolve: (v: number) => void, reject: (e: unknown) => void) {
      counter.n += 1;
      if (counter.n < 2) {
        reject(err);
      } else {
        resolve(value);
      }
    },
  } as unknown as Promise<number>;
}

describe("shared/source Source monad", () => {
  it("success: next receives data and complete fires", async () => {
    const r = await runToEnd(fromPromise(Promise.resolve(42)));
    expect(r.value).toBe(42);
    expect(r.completed).toBe(true);
    expect(r.error).toBeUndefined();
  });

  it("map transforms upstream data", async () => {
    const r = await runToEnd(fromPromise(Promise.resolve(2)).map(x => x * 10));
    expect(r.value).toBe(20);
  });

  it("toPromise resolves value", async () => {
    await expect(fromPromise(Promise.resolve(7)).toPromise()).resolves.toBe(7);
  });

  it("without retry, error passes through as AppError", async () => {
    const r = await runToEnd(fromPromise(Promise.reject(bizErr())));
    expect(r.error?.code).toBe("BIZ");
    expect(r.value).toBeUndefined();
  });

  it("filter match -> data passes; no match -> silent SKIP (complete only)", async () => {
    const pass = await runToEnd(fromPromise(Promise.resolve(5)).filter(x => x > 0));
    expect(pass.value).toBe(5);

    const skip = await runToEnd(fromPromise(Promise.resolve(5)).filter(() => false));
    expect(skip.value).toBeUndefined();
    expect(skip.error).toBeUndefined();
    expect(skip.completed).toBe(true);
  });

  it("catchError recovers with a value", async () => {
    const r = await runToEnd(failSource<number>(bizErr()).catchError(() => 99));
    expect(r.value).toBe(99);
  });

  it("catchError returns SKIP -> completes with SKIP symbol (unlike filter silent skip)", async () => {
    const r = await runToEnd(failSource<number>(bizErr()).catchError(() => SKIP));
    expect(r.value).toBe(SKIP);
    expect(r.error).toBeUndefined();
    expect(r.completed).toBe(true);
  });

  it("catchError returns another Source -> recovers with upstream result", async () => {
    const r = await runToEnd(failSource<number>(bizErr()).catchError(() => fromPromise(Promise.resolve(5))));
    expect(r.value).toBe(5);
  });

  it("transport error retries per count: retry(1) -> 2 runs total", async () => {
    const counter = { n: 0 };
    await runToEnd(fromPromise(rejectThenable(transportErr(), counter)).retry(1));
    expect(counter.n).toBe(2);
  });

  it("retry(2) + transport -> errors after 3 runs", async () => {
    const counter = { n: 0 };
    const r = await runToEnd(fromPromise(rejectThenable(transportErr(), counter)).retry(2));
    expect(counter.n).toBe(3);
    expect(r.error?.code).toBe("NET");
  });

  it("business error not retried by default (non-transient): retry(1) -> 1 run", async () => {
    const counter = { n: 0 };
    await runToEnd(fromPromise(rejectThenable(bizErr(), counter)).retry(1));
    expect(counter.n).toBe(1);
  });

  it("retryWhen hit -> business error also retries; no hit -> no retry", async () => {
    const yes = { n: 0 };
    await runToEnd(
      fromPromise(rejectThenable(bizErr(), yes))
        .retry(1)
        .retryWhen(() => true),
    );
    expect(yes.n).toBe(2);

    const no = { n: 0 };
    await runToEnd(
      fromPromise(rejectThenable(bizErr(), no))
        .retry(1)
        .retryWhen(() => false),
    );
    expect(no.n).toBe(1);
  });

  it("timeout turns hang into TIMEOUT error (transport, retryable)", async () => {
    vi.useFakeTimers();
    const pending = {
      then() {},
    } as unknown as Promise<number>;
    const r = runToEnd(fromPromise(pending).timeout(50));
    await vi.advanceTimersByTimeAsync(50);
    const result = await r;
    expect(result.error?.code).toBe("TIMEOUT");
    expect(result.error?.domain).toBe("transport");
    vi.useRealTimers();
  });

  it("suppress(true) suppresses sink, error still calls errCb", async () => {
    const sink = vi.fn();
    let errored = false;
    await new Promise<void>(resolve => {
      fromPromise(Promise.reject(bizErr()))
        .present(sink)
        .suppress(true)
        .subscribe({
          error: () => {
            errored = true;
            resolve();
          },
          complete: resolve,
        });
    });
    expect(errored).toBe(true);
    expect(sink).not.toHaveBeenCalled();
  });

  it("without suppress, error calls sink", async () => {
    const sink = vi.fn();
    await new Promise<void>(resolve => {
      fromPromise(Promise.reject(bizErr()))
        .present(sink)
        .subscribe({ error: () => resolve(), complete: () => resolve() });
    });
    expect(sink).toHaveBeenCalledOnce();
  });

  describe("await path shares operators with subscribe", () => {
    it("await through retry: transport error retries until success then resolves", async () => {
      const counter = { n: 0 };
      const source = fromPromise(recoverThenable(transportErr(), counter, 42)).retry(1);
      await expect(source).resolves.toBe(42);
      expect(counter.n).toBe(2);
    });

    it("await through sink: non-suppressed error goes to sink and rejects", async () => {
      const sink = vi.fn();
      const source = fromPromise<number>(Promise.reject(bizErr())).present(sink);
      await expect(source).rejects.toMatchObject({ code: "BIZ" });
      expect(sink).toHaveBeenCalledOnce();
    });

    it("await through timeout: hang settles as TIMEOUT, not pending forever", async () => {
      vi.useFakeTimers();
      const pending = {
        then() {},
      } as unknown as Promise<number>;
      let caught: unknown;
      const settled = fromPromise(pending)
        .timeout(50)
        .catch(e => {
          caught = e;
        });
      await vi.advanceTimersByTimeAsync(50);
      await settled;
      expect(caught).toMatchObject({ code: "TIMEOUT" });
      vi.useRealTimers();
    });

    it("await hitting SKIP settles as undefined, no hang", async () => {
      const skipped = fromPromise(Promise.resolve(5)).filter(() => false);
      await expect(skipped).resolves.toBeUndefined();
    });

    it("await and toPromise share settling: both go through retry", async () => {
      const counter = { n: 0 };
      const make = () => fromPromise(recoverThenable(transportErr(), counter, 7)).retry(1);
      await expect(make().toPromise()).resolves.toBe(7);
      counter.n = 0;
      await expect(make()).resolves.toBe(7);
      expect(counter.n).toBe(2);
    });
  });
});
