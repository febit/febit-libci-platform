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

describe("useFetch (read state machine)", () => {
  beforeEach(() => {
    setupPinia();
  });

  it("successful run -> success state + lastData + error undefined", async () => {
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

  it("empty array -> empty state", async () => {
    const factory = vi.fn(() => fromPromise(Promise.resolve([])));
    const { state, run } = withScope(() => useFetch(factory));
    await run();
    expect(state.value).toEqual({ kind: "empty", data: [] });
  });

  it("initial load failure -> error state (no stale data), run resolves undefined without throwing", async () => {
    const factory = vi.fn(() => fromPromise(Promise.reject(boom)));
    const { state, error, loading, run } = withScope(() => useFetch(factory));
    const data = await run();
    expect(data).toBeUndefined();
    expect(state.value).toEqual({ kind: "error", error: boom });
    expect(error.value).toEqual(boom);
    expect(loading.value).toBe(false);
  });

  it("refresh failure keeps stale data -> error state carries data", async () => {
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

  it("sync factory throw -> error state and resolves undefined (no stuck loading, no unhandled rejection)", async () => {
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

  it("new run replaces in-flight request: previous promise resolves undefined, not hangs", async () => {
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

  it("no requests after scope destruction (late debounced reload does not write to destroyed state)", async () => {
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

  it("retry reuses lastCtx", async () => {
    const factory = vi.fn<SourceFactory<number>>(ctx => fromPromise(Promise.resolve(ctx.page?.page ?? 0)));
    const { run, retry } = withScope(() => useFetch(factory));
    await run({ page: { page: 3, size: 20 } as Pageable });
    await retry();
    expect(factory).toHaveBeenCalledTimes(2);
    expect(factory.mock.calls[1]?.[0].page?.page).toBe(3);
  });

  it("refreshOn shorthand: fetches on mount + refetches on array source change", async () => {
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

  it("refreshOn object form deep: deep property changes also refetch", async () => {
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

  it("refreshOn object form immediate:false: no fetch on mount, only on source change", async () => {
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

  it("refreshOn object form enabled guard: skips refetch when condition is false", async () => {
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

describe("useFetchView (three initial states)", () => {
  beforeEach(() => {
    setupPinia();
  });

  it("in-flight on first load -> loading, closes on success", async () => {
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

  it("refresh failure keeps stale data -> does not flip to failed, avoids covering usable snapshot", async () => {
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
