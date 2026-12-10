/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { flushPromises } from "@vue/test-utils";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { effectScope } from "vue";
import { useNotifyStore } from "@/stores/notify";
import { fakeAppError } from "@/test-utils/app-error";
import { setupPinia } from "@/test-utils/pinia";
import { useMutation } from "./useMutation";

const boom = fakeAppError({ code: "BOOM", message: "boom", severity: "error", channel: "notify" });

function withScope<T>(fn: () => T): T {
  const scope = effectScope();
  let result!: T;
  scope.run(() => {
    result = fn();
  });
  return result;
}

describe("useMutation（写操作状态机）", () => {
  beforeEach(() => {
    setupPinia();
  });

  it("成功 → success 态 + onSuccess 携带 (data, vars)", async () => {
    const mutator = vi.fn(async (v: { n: number }) => ({ n: v.n * 2 }));
    const onSuccess = vi.fn();
    const m = withScope(() => useMutation(mutator, { onSuccess }));

    const result = await m.run({ n: 2 });
    expect(result).toEqual({ ok: true, data: { n: 4 } });
    expect(m.state.value).toEqual({ kind: "success", data: { n: 4 } });
    expect(m.loading.value).toBe(false);
    expect(onSuccess).toHaveBeenCalledWith({ n: 4 }, { n: 2 });
  });

  it("validation 错误 → fieldSink 收到错误，state 落 error 态", async () => {
    const err = fakeAppError({
      code: "INVALID",
      message: "x",
      domain: "validation",
      severity: "warn",
      fieldErrors: { name: "必填" },
    });
    const mutator = vi.fn(async () => {
      throw err;
    });
    const fieldSink = vi.fn();
    const m = withScope(() => useMutation(mutator, { fieldSink, errorsToCaller: true }));

    const result = await m.run({});
    expect(result).toEqual({ ok: false, error: err });
    expect(m.state.value).toEqual({ kind: "error", error: err });
    expect(fieldSink).toHaveBeenCalledWith(err);
    expect(useNotifyStore().notifications).toHaveLength(0);
  });

  it("非 validation 错误 → presenter 全局 toast", async () => {
    const err = fakeAppError({ code: "BUSY", message: "忙", severity: "error" });
    const mutator = vi.fn(async () => {
      throw err;
    });
    const m = withScope(() => useMutation(mutator, { fieldSink: vi.fn(), errorsToCaller: false }));

    await m.run({});
    expect(m.state.value).toEqual({ kind: "error", error: err });
    expect(useNotifyStore().notifications.length).toBeGreaterThan(0);
  });

  it("onSettled 无论成败均触发", async () => {
    const onSettled = vi.fn();
    const ok = withScope(() =>
      useMutation(
        vi.fn(async () => 1),
        { onSettled },
      ),
    );
    await ok.run({});
    expect(onSettled).toHaveBeenCalledTimes(1);

    const bad = withScope(() =>
      useMutation(
        vi.fn(async () => {
          throw boom;
        }),
        { onSettled },
      ),
    );
    await bad.run({});
    expect(onSettled).toHaveBeenCalledTimes(2);
  });

  it("withTag 分区生命周期互不干扰 + 记忆化复用", async () => {
    const m = withScope(() => useMutation(vi.fn(async (v: { n: number }) => v.n)));
    const t1 = m.withTag("a");
    const t2 = m.withTag("b");

    await t1.run({ n: 1 });
    expect(t1.state.value.kind).toBe("success");
    expect(t2.state.value.kind).toBe("idle");
    expect(m.state.value.kind).toBe("idle");
    expect(m.withTag("a")).toBe(t1);
  });

  it("同 slot 并发：按调用顺序执行，各自拿到自己的结果", async () => {
    const gates: (() => void)[] = [];
    const mutator = vi.fn(
      (v: { n: number }) =>
        new Promise<{ n: number }>(resolve => {
          gates.push(() => resolve(v));
        }),
    );
    const m = withScope(() => useMutation(mutator));

    const p1 = m.run({ n: 1 });
    const p2 = m.run({ n: 2 });
    gates[0]!();
    await flushPromises();
    gates[1]!();
    const [r1, r2] = await Promise.all([p1, p2]);
    expect(r1).toEqual({ ok: true, data: { n: 1 } });
    expect(r2).toEqual({ ok: true, data: { n: 2 } });
    expect(mutator).toHaveBeenCalledTimes(2);
  });

  it("并发 run 逐笔执行、保持调用顺序，不丢入参", async () => {
    const gates: ((v: string) => void)[] = [];
    const seen: string[] = [];
    const mutator = vi.fn((v: string) => {
      seen.push(v);
      return new Promise<string>(resolve => {
        gates.push(resolve);
      });
    });
    const m = withScope(() => useMutation(mutator, { errorsToCaller: true }));

    const p1 = m.run("a");
    const p2 = m.run("b");
    expect(seen).toEqual(["a"]);

    gates[0]!("a-done");
    await expect(p1).resolves.toEqual({ ok: true, data: "a-done" });
    await flushPromises();
    expect(seen).toEqual(["a", "b"]);

    gates[1]!("b-done");
    await expect(p2).resolves.toEqual({ ok: true, data: "b-done" });
    expect(mutator).toHaveBeenCalledTimes(2);
    expect(m.state.value).toEqual({ kind: "success", data: "b-done" });
  });

  it("onSuccess 抛错不改判结果（写操作已成功）", async () => {
    const m = withScope(() =>
      useMutation(async (v: number) => v * 2, {
        errorsToCaller: true,
        onSuccess: () => {
          throw new Error("observer boom");
        },
      }),
    );

    await expect(m.run(2)).resolves.toEqual({ ok: true, data: 4 });
    expect(m.state.value).toEqual({ kind: "success", data: 4 });
  });

  it("onSettled 抛错不会让 run 拒绝", async () => {
    const m = withScope(() =>
      useMutation(async (v: number) => v, {
        errorsToCaller: true,
        onSettled: () => {
          throw new Error("settle boom");
        },
      }),
    );

    await expect(m.run(1)).resolves.toEqual({ ok: true, data: 1 });
  });

  it("排队中前一笔失败不影响后一笔", async () => {
    const gates: { resolve: (v: string) => void; reject: (e: unknown) => void }[] = [];
    const m = withScope(() =>
      useMutation(
        () =>
          new Promise<string>((resolve, reject) => {
            gates.push({ resolve, reject });
          }),
        { errorsToCaller: true },
      ),
    );

    const p1 = m.run("a");
    const p2 = m.run("b");
    gates[0]!.reject(fakeAppError({ code: "QUEUE_FAIL_ONCE", message: "x", severity: "error" }));
    await expect(p1).resolves.toMatchObject({ ok: false });
    await flushPromises();

    gates[1]!.resolve("b-ok");
    await expect(p2).resolves.toEqual({ ok: true, data: "b-ok" });
    expect(m.state.value).toEqual({ kind: "success", data: "b-ok" });
  });

  it("无 fieldSink 无 errorsToCaller → 业务错误仍全局 toast（silent→loud）", async () => {
    const err = fakeAppError({ code: "BUSY_NO_SINK", message: "忙", severity: "error" });
    const mutator = vi.fn(async () => {
      throw err;
    });
    const m = withScope(() => useMutation(mutator));

    await m.run({});
    expect(m.state.value).toEqual({ kind: "error", error: err });
    expect(useNotifyStore().notifications.length).toBeGreaterThan(0);
  });

  it("errorsToCaller: true → 业务错误不 toast（由调用方 UI 呈现）", async () => {
    const err = fakeAppError({ code: "BUSY_INLINE", message: "忙", severity: "error" });
    const mutator = vi.fn(async () => {
      throw err;
    });
    const m = withScope(() => useMutation(mutator, { errorsToCaller: true }));

    await m.run({});
    expect(m.state.value).toEqual({ kind: "error", error: err });
    expect(useNotifyStore().notifications).toHaveLength(0);
  });

  // Dedupe covers the in-flight window only: it must clear on settle, or the slot never fires again.
  it("排队在上一笔 settle 后解除（含失败路径），失败不阻断后续", async () => {
    const gates: { resolve: (v: string) => void; reject: (e: unknown) => void }[] = [];
    const mutator = vi.fn(
      () =>
        new Promise<string>((rs, rj) => {
          gates.push({ resolve: rs, reject: rj });
        }),
    );
    const m = withScope(() => useMutation(mutator, { errorsToCaller: true }));

    const p1 = m.run({});
    expect(mutator).toHaveBeenCalledTimes(1);

    gates[0]!.reject(fakeAppError({ code: "FAIL_ONCE", message: "x", severity: "error" }));
    await expect(p1).resolves.toMatchObject({ ok: false });
    await flushPromises();

    const p2 = m.run({});
    expect(mutator).toHaveBeenCalledTimes(2);
    gates[1]!.resolve("ok");
    await expect(p2).resolves.toEqual({ ok: true, data: "ok" });
  });

  it("reset 把 state 打回 idle，清空 error / data / loading", async () => {
    const m = withScope(() => useMutation(vi.fn(async () => "v")));
    await m.run({});
    expect(m.state.value.kind).toBe("success");

    m.reset();
    expect(m.state.value).toEqual({ kind: "idle" });
    expect(m.error.value).toBeUndefined();
    expect(m.data.value).toBeUndefined();
    expect(m.loading.value).toBe(false);
  });

  it("tag.reset 只重置该 tag，不影响 root 与兄弟 tag", async () => {
    const m = withScope(() => useMutation(vi.fn(async (v: { n: number }) => v.n)));
    const a = m.withTag("a");
    const b = m.withTag("b");
    await a.run({ n: 1 });
    await b.run({ n: 2 });

    a.reset();
    expect(a.state.value).toEqual({ kind: "idle" });
    expect(b.state.value.kind).toBe("success");
    expect(m.state.value.kind).toBe("idle");
  });

  it("withTag 空 key 早失败（防静默落到共享槽位）", () => {
    const m = withScope(() => useMutation(vi.fn(async () => 1)));
    expect(() => m.withTag("")).toThrow("key 必为非空字符串");
  });

  it("tag 间在飞去重相互独立", async () => {
    const gates: ((v: number) => void)[] = [];
    const mutator = vi.fn(
      () =>
        new Promise<number>(r => {
          gates.push(r);
        }),
    );
    const m = withScope(() => useMutation(mutator));
    const a = m.withTag("a");
    const b = m.withTag("b");

    const pa = a.run({});
    const pb = b.run({});
    expect(mutator).toHaveBeenCalledTimes(2);

    gates[0]!(1);
    gates[1]!(2);
    await expect(pa).resolves.toEqual({ ok: true, data: 1 });
    await expect(pb).resolves.toEqual({ ok: true, data: 2 });
  });

  it("scope 卸载后清空 tag 注册表：again withTag 得到新句柄", async () => {
    const scope = effectScope();
    let m!: ReturnType<typeof useMutation<{ n: number }, number>>;
    scope.run(() => {
      m = useMutation(vi.fn(async (v: { n: number }) => v.n));
    });
    const a = m.withTag("a");
    await a.run({ n: 1 });

    scope.stop();
    expect(m.withTag("a")).not.toBe(a);
    expect(m.withTag("a").state.value).toEqual({ kind: "idle" });
  });

  // Observer callbacks are isolated: reporting a committed write as failed would make the user retry and write twice.
  it("onSuccess 抛错不影响结果，也不冒泡为未处理 rejection", async () => {
    const hookError = fakeAppError({ code: "SUCCESS_HOOK", message: "x", severity: "error" });
    const m = withScope(() =>
      useMutation(
        vi.fn(async () => 1),
        {
          errorsToCaller: true,
          onSuccess: () => {
            throw hookError;
          },
        },
      ),
    );

    await expect(m.run({})).resolves.toEqual({ ok: true, data: 1 });
    expect(m.state.value).toEqual({ kind: "success", data: 1 });
    expect(useNotifyStore().notifications).toHaveLength(0);
  });

  it("reset 后旧响应不写 state，也不触发 onSuccess / onSettled", async () => {
    let resolve!: (value: number) => void;
    const mutator = vi.fn(() => new Promise<number>(r => (resolve = r)));
    const onSuccess = vi.fn();
    const onSettled = vi.fn();
    const m = withScope(() => useMutation(mutator, { errorsToCaller: true, onSuccess, onSettled }));

    const pending = m.run({});
    m.reset();
    resolve(1);
    await pending;

    expect(m.state.value).toEqual({ kind: "idle" });
    expect(onSuccess).not.toHaveBeenCalled();
    expect(onSettled).not.toHaveBeenCalled();
  });
});
