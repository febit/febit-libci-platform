/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { CursorTableSourceConfig, TableSource } from "@/shared/table/source";
import { useCursorTableSource } from "@/shared/table/source";
import { flushPromises, mount } from "@vue/test-utils";
import { beforeEach, describe, expect, it, vi } from "vitest";
import type { IdRow } from "@/shared/table/__fixtures__/cursor";
import { failingSource as fail, pageSource as page, planMock, idRow as row } from "@/shared/table/__fixtures__/cursor";

const mocks = vi.hoisted(() => ({
  t: vi.fn((key: string) => `T:${key}`),
}));

vi.mock("vue-i18n", async importOriginal => ({
  ...(await importOriginal<typeof import("vue-i18n")>()),
  useI18n: () => ({ t: mocks.t }),
}));

// Single mount harness: append mode, keyed by `id`, size 50 are the shared fixture config, declared
// once so every case reuses it instead of re-inlining the component under test.
function setup(fetchMock: ReturnType<typeof vi.fn>, onError?: (e: unknown, q: unknown) => void) {
  const wrapper = mount({
    setup() {
      const src = useCursorTableSource<IdRow>({
        append: true,
        rowKey: "id",
        initialSize: 50,
        fetch: fetchMock as unknown as CursorTableSourceConfig<IdRow>["fetch"],
        onError,
      });
      return { src };
    },
  });
  const src = (wrapper.vm as unknown as { src: TableSource<IdRow> }).src;
  return { fetchMock, src };
}

describe("shared/table/useCursorTableSource (append)", () => {
  beforeEach(() => {
    mocks.t.mockClear();
  });

  it("first fetch (after=null) replaces top with page 1", async () => {
    const { src } = setup(planMock([{ rows: [row(1), row(2), row(3)], nextAfter: "a" }]));
    src.reload();
    await flushPromises();
    expect(src.rows.value.map(r => r.id)).toEqual([1, 2, 3]);
    expect(src.pager.loadedCount!.value).toBe(3);
  });

  it("loadMore appends and dedupes by rowKey", async () => {
    const { src } = setup(
      planMock([
        { rows: [row(1), row(2), row(3)], nextAfter: "a" }, // id:3 是 keyset 边界重复
        { rows: [row(3), row(4)], nextAfter: "b" },
        { rows: [], nextAfter: null },
      ]),
    );
    src.reload();
    await flushPromises();
    src.pager.loadMore?.();
    await flushPromises();
    expect(src.rows.value.map(r => r.id)).toEqual([1, 2, 3, 4]);
  });

  it("at cursor end stops appending, later loadMore is no-op", async () => {
    const { fetchMock, src } = setup(
      planMock([
        { rows: [row(1)], nextAfter: "a" },
        { rows: [row(2)], nextAfter: null },
      ]),
    );
    src.reload();
    await flushPromises();
    expect(src.pager.hasNext.value).toBe(true);
    src.pager.loadMore?.();
    await flushPromises();
    expect(src.pager.hasNext.value).toBe(false);
    expect(src.rows.value.map(r => r.id)).toEqual([1, 2]);
    // 尽头后再次 loadMore 不应重复抓取，也不增行。
    src.pager.loadMore?.();
    await flushPromises();
    expect(fetchMock).toHaveBeenCalledTimes(2);
    expect(src.rows.value.map(r => r.id)).toEqual([1, 2]);
  });

  it("refresh restarts accumulation from top", async () => {
    const { src } = setup(
      planMock([
        { rows: [row(1), row(2)], nextAfter: "a" },
        { rows: [row(3)], nextAfter: "b" },
        { rows: [row(4)], nextAfter: null },
      ]),
    );
    src.reload();
    await flushPromises();
    src.pager.loadMore?.();
    await flushPromises();
    expect(src.rows.value.map(r => r.id)).toEqual([1, 2, 3]);

    src.refresh();
    await flushPromises();
    expect(src.rows.value.map(r => r.id)).toEqual([1, 2]); // 回顶重置，而非 1,2,3,1,2
  });

  it("first fetch failure sets error, fires onError, no rows", async () => {
    const onError = vi.fn();
    const { src } = setup(
      vi.fn(() => fail()),
      onError,
    );
    src.reload();
    await flushPromises();
    expect(src.isError.value).toBe(true);
    expect(onError).toHaveBeenCalledTimes(1);
    expect(src.rows.value).toEqual([]);
  });

  it("loadMore failure keeps accumulated rows, still fires onError", async () => {
    const onError = vi.fn();
    const fetchMock = vi.fn((q: { after: string | number | null }) =>
      q.after == null ? page([row(1), row(2), row(3)], "a") : fail(),
    );
    const { src } = setup(fetchMock, onError);
    src.reload();
    await flushPromises();
    expect(src.rows.value.map(r => r.id)).toEqual([1, 2, 3]);
    src.pager.loadMore?.();
    await flushPromises();
    expect(src.isError.value).toBe(true);
    expect(onError).toHaveBeenCalledTimes(1);
    expect(src.rows.value.map(r => r.id)).toEqual([1, 2, 3]); // 累积保留，失败不破坏已有数据
  });

  it("retry resumes from last cursor and keeps accumulating", async () => {
    const onError = vi.fn();
    const fetchMock = vi.fn();
    fetchMock.mockReturnValueOnce(page([row(1), row(2), row(3)], "a"));
    fetchMock.mockReturnValueOnce(fail());
    fetchMock.mockReturnValueOnce(page([row(3), row(4)], "b")); // retry 重新拉 after='a'
    const { src } = setup(fetchMock, onError);
    src.reload();
    await flushPromises();
    src.pager.loadMore?.();
    await flushPromises();
    expect(src.isError.value).toBe(true);
    expect(src.rows.value.map(r => r.id)).toEqual([1, 2, 3]);
    src.retry();
    await flushPromises();
    expect(src.isError.value).toBe(false);
    expect(src.rows.value.map(r => r.id)).toEqual([1, 2, 3, 4]); // 去重追加 row(3),row(4)
  });

  it("two sync loadMore calls trigger one fetch", async () => {
    const { fetchMock, src } = setup(
      planMock([
        { rows: [row(1), row(2), row(3)], nextAfter: "a" },
        { rows: [row(4), row(5)], nextAfter: "b" },
      ]),
    );
    src.reload();
    await flushPromises();
    expect(fetchMock).toHaveBeenCalledTimes(1); // 首拉
    // 同一 tick 内连续触发两次：第二次应被同步置位的 busy 拦下，而非再发一次 fetch（否则 keyset 游标重复推进）。
    src.pager.loadMore?.();
    src.pager.loadMore?.();
    await flushPromises();
    expect(fetchMock).toHaveBeenCalledTimes(2); // 仅一次 loadMore 抓取
  });
});
