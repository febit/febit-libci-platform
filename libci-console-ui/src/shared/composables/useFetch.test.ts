/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { FetchHandle, SourceFactory } from "./useFetch";
import { useFetch, useFetchView } from "./useFetch";
import type { Pageable } from "@/shared/contract";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { effectScope, nextTick, ref } from "vue";
import { fromPromise, SourceImpl } from "@/shared/source";
import { fakeAppError } from "@/test-utils/app-error";
import { setupPinia } from "@/test-utils/pinia";

function withScope<T>(fn: () => T): T {
  const scope = effectScope();
  let result!: T;
  scope.run(() => {
    result = fn();
  });
  return result;
}

const boom = fakeAppError({ code: "BOOM", message: "boom", severity: "error", channel: "notify" });

describe("useFetch（读侧状态机）", () => {
  beforeEach(() => {
    setupPinia();
  });

  it("run 成功 → success 态 + lastData + error undefined", async () => {
    const factory = vi.fn(() => fromPromise(Promise.resolve([1, 2])));
    const { state, error, loading, lastData, run } = withScope(() => useFetch(factory));
    expect(state.value.kind).toBe("idle");

    const data = await run();
    expect(data).toEqual([1, 2]);
    expect(state.value).toEqual({ kind: "success", data: [1, 2] });
    expect(error.value).toBeUndefined();
    expect(loading.value).toBe(false);
    expect(lastData.value).toEqual([1, 2]);
  });

  it("空数组 → empty 态", async () => {
    const factory = vi.fn(() => fromPromise(Promise.resolve([])));
    const { state, run } = withScope(() => useFetch(factory));
    await run();
    expect(state.value).toEqual({ kind: "empty", data: [] });
  });

  it("初始加载失败 → error 态（无旧数据），run 兑现 undefined 不抛", async () => {
    const factory = vi.fn(() => fromPromise(Promise.reject(boom)));
    const { state, error, loading, run } = withScope(() => useFetch(factory));
    const data = await run();
    expect(data).toBeUndefined();
    expect(state.value).toEqual({ kind: "error", error: boom });
    expect(error.value).toEqual(boom);
    expect(loading.value).toBe(false);
  });

  it("刷新失败保留旧数据 → error 态携带 data", async () => {
    let shouldFail = false;
    const factory: SourceFactory<number[]> = () =>
      shouldFail ? fromPromise(Promise.reject(boom)) : fromPromise(Promise.resolve([1]));
    const { state, run } = withScope(() => useFetch(factory));
    await run();
    expect(state.value).toEqual({ kind: "success", data: [1] });

    shouldFail = true;
    await run();
    expect(state.value).toEqual({ kind: "error", error: boom, data: [1] });
  });

  it("factory 同步抛错 → 落 error 态并兑现 undefined（不卡 loading、不产生未处理拒绝）", async () => {
    const factory = vi.fn<SourceFactory<number[]>>(() => {
      throw new Error("project not loaded");
    });
    const { state, error, loading, run } = withScope(() => useFetch(factory, { errorsToCaller: true }));

    const data = await run();
    expect(data).toBeUndefined();
    expect(state.value.kind).toBe("error");
    expect(error.value?.code).toBe("CLIENT_ERROR");
    expect(error.value?.message).toBe("project not loaded");
    expect(loading.value).toBe(false);
  });

  it("新一轮 run 取代在途请求：上一轮 Promise 兑现 undefined 而非悬挂", async () => {
    const resolvers: ((v: number[]) => void)[] = [];
    const factory: SourceFactory<number[]> = () =>
      new SourceImpl<number[]>(() => new Promise<number[]>(resolve => resolvers.push(resolve)));
    const { run } = withScope(() => useFetch(factory, { errorsToCaller: true }));

    const first = run();
    const second = run();
    await expect(first).resolves.toBeUndefined();

    resolvers[0]?.([1]);
    resolvers[1]?.([2]);
    await expect(second).resolves.toEqual([2]);
  });

  it("scope 销毁后 run 不再发请求（防抖 reload 的迟到触发不写回已销毁状态）", async () => {
    const factory = vi.fn(() => fromPromise(Promise.resolve([1])));
    const scope = effectScope();
    let fetch!: FetchHandle<number[]>;
    scope.run(() => {
      fetch = useFetch(factory);
    });
    scope.stop();

    await expect(fetch.run()).resolves.toBeUndefined();
    expect(factory).not.toHaveBeenCalled();
  });

  it("retry 复用 lastCtx", async () => {
    const factory = vi.fn<SourceFactory<number>>(ctx => fromPromise(Promise.resolve(ctx.page?.page ?? 0)));
    const { run, retry } = withScope(() => useFetch(factory));
    await run({ page: { page: 3, size: 20 } as Pageable });
    await retry();
    expect(factory).toHaveBeenCalledTimes(2);
    expect(factory.mock.calls[1]?.[0].page?.page).toBe(3);
  });

  it("refreshOn 快捷形态：挂载即拉 + 数组源变化重拉", async () => {
    const a = ref(0);
    const b = ref(0);
    const factory = vi.fn(() => fromPromise(Promise.resolve([a.value, b.value])));
    const { state } = withScope(() => useFetch(factory, { refreshOn: [a, b] }));
    await nextTick();
    expect(factory).toHaveBeenCalledTimes(1);
    expect(state.value.kind).toBe("success");

    a.value = 1;
    await nextTick();
    expect(factory).toHaveBeenCalledTimes(2);
  });

  it("refreshOn 对象形态 deep：深层对象属性变更也触发重拉", async () => {
    const source = ref({ q: "" });
    const factory = vi.fn(() => fromPromise(Promise.resolve([source.value.q])));
    const { state } = withScope(() => useFetch(factory, { refreshOn: { sources: source, deep: true } }));
    await nextTick();
    expect(factory).toHaveBeenCalledTimes(1);
    expect(state.value.kind).toBe("success");

    source.value.q = "abc";
    await nextTick();
    expect(factory).toHaveBeenCalledTimes(2);
  });

  it("refreshOn 对象形态 immediate:false：挂载不拉，仅源变化才拉", async () => {
    const trigger = ref(0);
    const factory = vi.fn(() => fromPromise(Promise.resolve([1])));
    const { state } = withScope(() => useFetch(factory, { refreshOn: { sources: trigger, immediate: false } }));
    await nextTick();
    expect(factory).toHaveBeenCalledTimes(0);
    expect(state.value.kind).toBe("idle");

    trigger.value = 1;
    await nextTick();
    expect(factory).toHaveBeenCalledTimes(1);
  });

  it("refreshOn 对象形态 enabled 守卫：条件不满足时跳过重拉", async () => {
    const trigger = ref(0);
    let ready = false;
    const factory = vi.fn(() => fromPromise(Promise.resolve([1])));
    const { state } = withScope(() => useFetch(factory, { refreshOn: { sources: trigger, enabled: () => ready } }));
    await nextTick();
    expect(factory).toHaveBeenCalledTimes(0);

    trigger.value = 1;
    await nextTick();
    expect(factory).toHaveBeenCalledTimes(0);

    ready = true;
    trigger.value = 2;
    await nextTick();
    expect(factory).toHaveBeenCalledTimes(1);
    expect(state.value.kind).toBe("success");
  });
});

describe("useFetchView（首屏三态）", () => {
  beforeEach(() => {
    setupPinia();
  });

  it("首屏在途 → loading，成功后关闭", async () => {
    let resolve!: (rows: number[]) => void;
    const factory: SourceFactory<number[]> = () =>
      new SourceImpl<number[]>(() => new Promise<number[]>(r => (resolve = r)));
    const { handle, view } = withScope(() => {
      const handle = useFetch(factory, { errorsToCaller: true });
      return { handle, view: useFetchView(handle) };
    });

    const run = handle.run();
    expect(view.loading.value).toBe(true);
    expect(view.failed.value).toBe(false);

    resolve([1]);
    await run;
    expect(view.loading.value).toBe(false);
    expect(view.failed.value).toBe(false);
  });

  it("刷新失败保留旧数据 → 不翻回 failed，避免用错误态盖住可用快照", async () => {
    let shouldFail = false;
    const factory: SourceFactory<number[]> = () =>
      shouldFail ? fromPromise(Promise.reject(boom)) : fromPromise(Promise.resolve([1]));
    const { handle, view } = withScope(() => {
      const handle = useFetch(factory, { errorsToCaller: true });
      return { handle, view: useFetchView(handle) };
    });

    await handle.run();

    shouldFail = true;
    await handle.run();
    expect(view.failed.value).toBe(false);
    expect(view.loading.value).toBe(false);
  });
});
