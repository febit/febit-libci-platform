/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { AccountPublicVO } from "@/api/schema";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { AccountsApi } from "@/api";
import { useAccountBriefStore } from "@/stores/accountBrief";
import { setupPinia } from "@/test-utils/pinia";

vi.mock("@/api", () => ({
  AccountsApi: { briefs: vi.fn() },
}));

const briefs = vi.mocked(AccountsApi.briefs);

describe("stores/accountBrief ensure 缓存/去重算法", () => {
  beforeEach(() => {
    setupPinia();
    briefs.mockReset();
  });

  it("空 id 列表 → 不发请求", async () => {
    await useAccountBriefStore().ensure([]);
    expect(briefs).not.toHaveBeenCalled();
  });

  it("含 null / undefined → 跳过且不发请求", async () => {
    await useAccountBriefStore().ensure([null, undefined] as unknown as number[]);
    expect(briefs).not.toHaveBeenCalled();
  });

  it("重复 id 去重 → 仅请求一次且 body.ids 升序去重", async () => {
    briefs.mockResolvedValue([{ id: 1 }, { id: 2 }] as unknown as AccountPublicVO[]);
    await useAccountBriefStore().ensure([1, 1, 2, 2]);
    expect(briefs).toHaveBeenCalledOnce();
    expect(briefs.mock.calls[0]![0].body.ids).toEqual([1, 2]);
    expect(useAccountBriefStore().byId(1)).toEqual({ id: 1 });
    expect(useAccountBriefStore().byId(2)).toEqual({ id: 2 });
  });

  it("缺失标记：返回中不含的 id 记为 missing，后续 ensure 不再请求", async () => {
    briefs.mockResolvedValue([{ id: 1 }] as unknown as AccountPublicVO[]);
    const store = useAccountBriefStore();
    await store.ensure([1, 2]);
    expect(store.byId(1)).toEqual({ id: 1 });
    expect(store.byId(2)).toBeUndefined();

    await store.ensure([2]);
    expect(briefs).toHaveBeenCalledOnce();
  });

  it("缺失记录 60s 后过期，可再次请求并命中", async () => {
    vi.useFakeTimers();
    try {
      briefs.mockResolvedValueOnce([] as unknown as AccountPublicVO[]);
      briefs.mockResolvedValueOnce([{ id: 2 }] as unknown as AccountPublicVO[]);
      const store = useAccountBriefStore();

      await store.ensure([2]);
      expect(briefs).toHaveBeenCalledTimes(1);

      vi.advanceTimersByTime(61_000);
      await store.ensure([2]);
      expect(briefs).toHaveBeenCalledTimes(2);
      expect(store.byId(2)).toEqual({ id: 2 });
    } finally {
      vi.useRealTimers();
    }
  });

  it("invalidate 立即清除缺失记录（账号刚被创建）", async () => {
    briefs.mockResolvedValue([] as unknown as AccountPublicVO[]);
    const store = useAccountBriefStore();

    await store.ensure([3]);
    expect(briefs).toHaveBeenCalledTimes(1);

    store.invalidate(3);
    await store.ensure([3]);
    expect(briefs).toHaveBeenCalledTimes(2);
  });

  it("inflight 合并：并发 ensure 同批 id 仅发一次请求", async () => {
    let release!: () => void;
    briefs.mockImplementation(
      () =>
        new Promise(res => {
          release = () => res([{ id: 1 }, { id: 2 }] as unknown as AccountPublicVO[]);
        }),
    );
    const store = useAccountBriefStore();
    const p1 = store.ensure([1, 2]);
    const p2 = store.ensure([1, 2]);
    release();
    await Promise.all([p1, p2]);
    expect(briefs).toHaveBeenCalledOnce();
  });

  it("seed 预置 → 命中缓存，不触发请求；缓存命中后也不重复请求", async () => {
    const store = useAccountBriefStore();
    store.seed({ id: 9, username: "seeded" } as AccountPublicVO);
    await store.ensure([9]);
    expect(briefs).not.toHaveBeenCalled();
    expect(store.byId(9)).toEqual({ id: 9, username: "seeded" });
  });

  it("缓存命中 → 不重复请求", async () => {
    briefs.mockResolvedValue([{ id: 1 }] as AccountPublicVO[]);
    const store = useAccountBriefStore();
    await store.ensure([1]);
    await store.ensure([1]);
    expect(briefs).toHaveBeenCalledOnce();
  });
});
