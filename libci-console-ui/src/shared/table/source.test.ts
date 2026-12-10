/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { flushPromises } from "@vue/test-utils";
import { describe, expect, it, vi } from "vitest";
import { effectScope, nextTick } from "vue";
import { fromPromise } from "@/shared/source";
import {
  defaultToWire,
  isFilterFieldDef,
  normalizeFilters,
  useFilterBar,
  useOffsetTableSource,
} from "@/shared/table/source";
import { isDefaultValue } from "@/shared/utils/filter";

// The pager resolves its labels through useI18n at creation time; keep the rest of the module (createI18n) intact.
vi.mock("vue-i18n", async importOriginal => {
  const actual = await importOriginal<typeof import("vue-i18n")>();
  return { ...actual, useI18n: () => ({ t: (key: string) => key }) };
});

function withScope<T>(fn: () => T): T {
  const scope = effectScope();
  let result!: T;
  scope.run(() => {
    result = fn();
  });
  return result;
}

interface DemoFilter {
  keyword: string;
  upper: string;
}

describe("useFilterBar（筛选条状态机）", () => {
  describe("defaultToWire（默认字段序列化）", () => {
    it("空值 → undefined（不进入查询）", () => {
      expect(defaultToWire("")).toBeUndefined();
      expect(defaultToWire(null)).toBeUndefined();
      expect(defaultToWire(undefined)).toBeUndefined();
      expect(defaultToWire([])).toBeUndefined();
    });

    it("有值 → 原样透传", () => {
      expect(defaultToWire("x")).toBe("x");
      expect(defaultToWire(0)).toBe(0);
      expect(defaultToWire(false)).toBe(false);
      expect(defaultToWire([1])).toBeDefined();
    });
  });

  describe("isFilterFieldDef", () => {
    it("含 init + toWire 的对象判定为字段定义", () => {
      expect(isFilterFieldDef({ init: "", toWire: (v: unknown) => v })).toBe(true);
    });
    it("普通值 / 缺字段 / null 判定为非字段定义", () => {
      expect(isFilterFieldDef("x")).toBe(false);
      expect(isFilterFieldDef({ init: "" })).toBe(false);
      expect(isFilterFieldDef(null)).toBe(false);
    });
  });

  describe("isDefaultValue（默认值判定）", () => {
    it("普通对象按结构浅比较：字段相等即视为默认", () => {
      const def = { from: "2026-06-06T00:00:00Z", to: "2026-09-06T00:00:00Z" };
      expect(isDefaultValue({ from: "2026-06-06T00:00:00Z", to: "2026-09-06T00:00:00Z" }, def)).toBe(true);
    });
    it("结构不同（区间被改动）则视为已生效", () => {
      const def = { from: "2026-06-06T00:00:00Z", to: "2026-09-06T00:00:00Z" };
      expect(isDefaultValue({ from: "2026-08-01T00:00:00Z", to: "2026-09-06T00:00:00Z" }, def)).toBe(false);
    });
    it("null 与对象互比不为默认", () => {
      expect(isDefaultValue(null, { from: "a", to: "b" })).toBe(false);
      expect(isDefaultValue({ from: "a", to: "b" }, null)).toBe(false);
    });
  });

  describe("normalizeFilters", () => {
    it("undefined → 空对象", () => {
      expect(normalizeFilters(undefined)).toEqual({});
    });
    it("普通值自动包裹 defaultToWire", () => {
      const out = normalizeFilters({ keyword: "" });
      expect(out.keyword && isFilterFieldDef(out.keyword)).toBe(true);
    });
    it("已是字段定义则原样保留", () => {
      const def = { init: "", toWire: () => 1 };
      expect(normalizeFilters({ a: def }).a).toBe(def);
    });
  });

  describe("useFilterBar（实例）", () => {
    it("model 按 init 初始化；wire 对 init 即非空的字段仍序列化", () => {
      const bar = withScope(() =>
        useFilterBar<DemoFilter>({
          keyword: { init: "", toWire: defaultToWire },
          upper: { init: "a", toWire: v => (v ? v.toUpperCase() : undefined) },
        }),
      );
      expect(bar.model.keyword).toBe("");
      expect(bar.model.upper).toBe("a");
      expect(bar.wire.value).toEqual({ upper: "A" });
      bar.model.upper = "b";
      expect(bar.wire.value).toEqual({ upper: "B" });
    });

    it("active 仅在字段偏离 init 时为 true", () => {
      const bar = withScope(() =>
        useFilterBar<{ keyword: string }>({
          keyword: { init: "", toWire: defaultToWire },
        }),
      );
      expect(bar.active.value).toBe(false);
      bar.model.keyword = "x";
      expect(bar.active.value).toBe(true);
      bar.model.keyword = "";
      expect(bar.active.value).toBe(false);
    });

    it("clear 复位到 init", () => {
      const bar = withScope(() =>
        useFilterBar<{ keyword: string }>({
          keyword: { init: "", toWire: defaultToWire },
        }),
      );
      bar.model.keyword = "x";
      bar.clear();
      expect(bar.model.keyword).toBe("");
      expect(bar.active.value).toBe(false);
    });
  });
});

interface PageRow {
  id: number;
}

/** Page 1 has one row; every other page is empty and reports `total = 10` (one row left in the table). */
function makePagedSource(pages: number[], total = 10) {
  return withScope(() =>
    useOffsetTableSource<PageRow, Record<string, never>>({
      rowKey: "id",
      initialSize: 10,
      fetch: ({ page }) => {
        pages.push(page.page);
        return fromPromise(
          Promise.resolve({
            rows: page.page === 1 ? [{ id: 1 }] : [],
            meta: { page: page.page, size: 10, total },
          }),
        );
      },
    }),
  );
}

/** Only `lastPageHasRows` exists; `total` is what the server now reports (the dataset shrank). */
function makeShrinkingSource(pages: number[], total: number, lastPageHasRows: number) {
  return withScope(() =>
    useOffsetTableSource<PageRow, Record<string, never>>({
      rowKey: "id",
      initialSize: 10,
      fetch: ({ page }) => {
        pages.push(page.page);
        return fromPromise(
          Promise.resolve({
            rows: page.page === lastPageHasRows ? [{ id: 1 }] : [],
            meta: { page: page.page, size: 10, total },
          }),
        );
      },
    }),
  );
}

describe("useOffsetTableSource（空页回退）", () => {
  it("删除后当前页已失效 → 自动回到上一页", async () => {
    const pages: number[] = [];
    const source = makePagedSource(pages);

    source.gotoPage?.(2);
    await flushPromises();
    await nextTick();
    await flushPromises();

    expect(pages).toContain(2);
    expect(pages.at(-1)).toBe(1);
    expect(source.pager.request.value).toMatchObject({ page: 1 });
    expect(source.rows.value).toHaveLength(1);
  });

  it("只在第一页且为空时原地不动（没有上一页）", async () => {
    const pages: number[] = [];
    const source = makePagedSource(pages, 0);

    source.refresh();
    await flushPromises();
    await nextTick();
    await flushPromises();

    expect(pages).toEqual([1]);
    expect(source.pager.request.value).toMatchObject({ page: 1 });
  });

  it("空页按 total 直接跳到最后一页，不逐页回退", async () => {
    const pages: number[] = [];
    // Dataset shrank to 25 rows: the last page is 3, while the user sits on page 6.
    const source = makeShrinkingSource(pages, 25, 3);

    source.gotoPage?.(6);
    await flushPromises();
    await nextTick();
    await flushPromises();

    expect(pages).toEqual([6, 3]);
    expect(source.pager.request.value).toMatchObject({ page: 3 });
    expect(source.rows.value).toHaveLength(1);
  });

  it("空页仍在有效页码范围内时不再自动回退", async () => {
    const pages: number[] = [];
    // Page 3 is empty although total says it exists: retrying or stepping back could only loop.
    const source = makeShrinkingSource(pages, 30, 99);

    source.gotoPage?.(3);
    await flushPromises();
    await nextTick();
    await flushPromises();

    expect(pages).toEqual([3]);
    expect(source.pager.request.value).toMatchObject({ page: 3 });
  });
});
