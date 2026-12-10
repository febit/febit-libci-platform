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
  it("成功：next 收到数据且 complete 触发", async () => {
    const r = await runToEnd(fromPromise(Promise.resolve(42)));
    expect(r.value).toBe(42);
    expect(r.completed).toBe(true);
    expect(r.error).toBeUndefined();
  });

  it("map 变换上游数据", async () => {
    const r = await runToEnd(fromPromise(Promise.resolve(2)).map(x => x * 10));
    expect(r.value).toBe(20);
  });

  it("toPromise 正常 resolve 值", async () => {
    await expect(fromPromise(Promise.resolve(7)).toPromise()).resolves.toBe(7);
  });

  it("无 retry 时错误直接透传为 AppError", async () => {
    const r = await runToEnd(fromPromise(Promise.reject(bizErr())));
    expect(r.error?.code).toBe("BIZ");
    expect(r.value).toBeUndefined();
  });

  it("filter 命中 → 数据通过；filter 不命中 → 静默 SKIP（仅 complete）", async () => {
    const pass = await runToEnd(fromPromise(Promise.resolve(5)).filter(x => x > 0));
    expect(pass.value).toBe(5);

    const skip = await runToEnd(fromPromise(Promise.resolve(5)).filter(() => false));
    expect(skip.value).toBeUndefined();
    expect(skip.error).toBeUndefined();
    expect(skip.completed).toBe(true);
  });

  it("catchError 恢复为值", async () => {
    const r = await runToEnd(failSource<number>(bizErr()).catchError(() => 99));
    expect(r.value).toBe(99);
  });

  it("catchError 返回 SKIP → 以 SKIP 符号作为值完成（区别于 filter 静默吞掉）", async () => {
    const r = await runToEnd(failSource<number>(bizErr()).catchError(() => SKIP));
    expect(r.value).toBe(SKIP);
    expect(r.error).toBeUndefined();
    expect(r.completed).toBe(true);
  });

  it("catchError 返回另一个 Source → 恢复为上游结果", async () => {
    const r = await runToEnd(failSource<number>(bizErr()).catchError(() => fromPromise(Promise.resolve(5))));
    expect(r.value).toBe(5);
  });

  it("transport 错误按 retry 次数重试：retry(1) → 共执行 2 次", async () => {
    const counter = { n: 0 };
    await runToEnd(fromPromise(rejectThenable(transportErr(), counter)).retry(1));
    expect(counter.n).toBe(2);
  });

  it("retry(2) + transport → 共执行 3 次后报错", async () => {
    const counter = { n: 0 };
    const r = await runToEnd(fromPromise(rejectThenable(transportErr(), counter)).retry(2));
    expect(counter.n).toBe(3);
    expect(r.error?.code).toBe("NET");
  });

  it("business 错误默认不重试（非 transient）：retry(1) → 仅执行 1 次", async () => {
    const counter = { n: 0 };
    await runToEnd(fromPromise(rejectThenable(bizErr(), counter)).retry(1));
    expect(counter.n).toBe(1);
  });

  it("retryWhen 命中 → business 错误也进入重试；未命中 → 不重试", async () => {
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

  it("timeout 将挂起转为 TIMEOUT 错误（transport，可重试）", async () => {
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

  it("suppress(true) 抑制 sink，但错误仍回调 errCb", async () => {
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

  it("未 suppress 时错误回调 sink", async () => {
    const sink = vi.fn();
    await new Promise<void>(resolve => {
      fromPromise(Promise.reject(bizErr()))
        .present(sink)
        .subscribe({ error: () => resolve(), complete: () => resolve() });
    });
    expect(sink).toHaveBeenCalledOnce();
  });

  describe("await 路径与 subscribe 共用算子", () => {
    it("await 经过 retry：transport 错误重试到成功后 resolve", async () => {
      const counter = { n: 0 };
      const source = fromPromise(recoverThenable(transportErr(), counter, 42)).retry(1);
      await expect(source).resolves.toBe(42);
      expect(counter.n).toBe(2);
    });

    it("await 经过 sink：未 suppress 的错误落到 sink 且 reject", async () => {
      const sink = vi.fn();
      const source = fromPromise<number>(Promise.reject(bizErr())).present(sink);
      await expect(source).rejects.toMatchObject({ code: "BIZ" });
      expect(sink).toHaveBeenCalledOnce();
    });

    it("await 经过 timeout：挂起被 TIMEOUT 结算而非永久 pending", async () => {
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

    it("await 命中 SKIP 时结算为 undefined，不悬挂", async () => {
      const skipped = fromPromise(Promise.resolve(5)).filter(() => false);
      await expect(skipped).resolves.toBeUndefined();
    });

    it("await 与 toPromise 共用结算：两者都走 retry", async () => {
      const counter = { n: 0 };
      const make = () => fromPromise(recoverThenable(transportErr(), counter, 7)).retry(1);
      await expect(make().toPromise()).resolves.toBe(7);
      counter.n = 0;
      await expect(make()).resolves.toBe(7);
      expect(counter.n).toBe(2);
    });
  });
});
