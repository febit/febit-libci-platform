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

describe("useFilterBar (filter bar state machine)", () => {
  describe("defaultToWire (default field serialization)", () => {
    it("empty value -> undefined", () => {
      expect(defaultToWire("")).toBeUndefined();
      expect(defaultToWire(null)).toBeUndefined();
      expect(defaultToWire(undefined)).toBeUndefined();
      expect(defaultToWire([])).toBeUndefined();
    });

    it("non-empty value passes through", () => {
      expect(defaultToWire("x")).toBe("x");
      expect(defaultToWire(0)).toBe(0);
      expect(defaultToWire(false)).toBe(false);
      expect(defaultToWire([1])).toBeDefined();
    });
  });

  describe("isFilterFieldDef", () => {
    it("object with init + toWire is a field def", () => {
      expect(isFilterFieldDef({ init: "", toWire: (v: unknown) => v })).toBe(true);
    });
    it("plain values / missing field / null are not field defs", () => {
      expect(isFilterFieldDef("x")).toBe(false);
      expect(isFilterFieldDef({ init: "" })).toBe(false);
      expect(isFilterFieldDef(null)).toBe(false);
    });
  });

  describe("isDefaultValue (default check)", () => {
    it("plain object shallow compare: equal fields mean default", () => {
      const def = { from: "2026-06-06T00:00:00Z", to: "2026-09-06T00:00:00Z" };
      expect(isDefaultValue({ from: "2026-06-06T00:00:00Z", to: "2026-09-06T00:00:00Z" }, def)).toBe(true);
    });
    it("different structure counts as active", () => {
      const def = { from: "2026-06-06T00:00:00Z", to: "2026-09-06T00:00:00Z" };
      expect(isDefaultValue({ from: "2026-08-01T00:00:00Z", to: "2026-09-06T00:00:00Z" }, def)).toBe(false);
    });
    it("null vs object is not default", () => {
      expect(isDefaultValue(null, { from: "a", to: "b" })).toBe(false);
      expect(isDefaultValue({ from: "a", to: "b" }, null)).toBe(false);
    });
  });

  describe("normalizeFilters", () => {
    it("undefined -> empty object", () => {
      expect(normalizeFilters(undefined)).toEqual({});
    });
    it("plain values wrapped with defaultToWire", () => {
      const out = normalizeFilters({ keyword: "" });
      expect(out.keyword && isFilterFieldDef(out.keyword)).toBe(true);
    });
    it("keeps existing field defs", () => {
      const def = { init: "", toWire: () => 1 };
      expect(normalizeFilters({ a: def }).a).toBe(def);
    });
  });

  describe("useFilterBar (instance)", () => {
    it("model initializes from init; wire serializes non-empty init", () => {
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

    it("active true only when field differs from init", () => {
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

    it("clear resets to init", () => {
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

describe("useOffsetTableSource (empty page fallback)", () => {
  it("stale page after delete -> falls back to previous", async () => {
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

  it("stays put on empty first page", async () => {
    const pages: number[] = [];
    const source = makePagedSource(pages, 0);

    source.refresh();
    await flushPromises();
    await nextTick();
    await flushPromises();

    expect(pages).toEqual([1]);
    expect(source.pager.request.value).toMatchObject({ page: 1 });
  });

  it("empty page jumps to last by total, no step-back", async () => {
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

  it("no fallback when empty page is still in range", async () => {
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
