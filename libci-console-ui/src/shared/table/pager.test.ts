/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { PaginationInfo, PaginationProps } from "naive-ui";
import type { EffectScope } from "vue";
import { effectScope, ref } from "vue";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";

import LcCursorPager from "@/shared/table/LcCursorPager.vue";
import LcCursorLoadMore from "@/shared/table/LcCursorLoadMore.vue";
import { createLcCursorPager, createListPager, createOffsetPager } from "@/shared/table/pager";

/** Offset pager's pagination config (never false). */
function paginationOf(pager: { pagination: { value: false | PaginationProps } }): PaginationProps {
  const value = pager.pagination.value;
  if (value === false) {
    throw new Error("expected a pagination config");
  }
  return value;
}

vi.mock("vue-i18n", async importOriginal => ({
  ...(await importOriginal<typeof import("vue-i18n")>()),
  useI18n: () => ({ t: (key: string) => key }),
}));

function makeHooks() {
  return { refresh: vi.fn(), busy: ref(false), onNavigate: vi.fn() };
}

describe("table pager", () => {
  describe("offset pager", () => {
    let scope: EffectScope;
    let hooks: ReturnType<typeof makeHooks>;

    beforeEach(() => {
      hooks = makeHooks();
      scope = effectScope();
    });
    afterEach(() => scope.stop());

    it("initializes at page 1 with default size and no navigation", () => {
      const pager = scope.run(() => createOffsetPager({}, hooks))!;
      expect(pager.kind).toBe("offset");
      expect(pager.request.value).toEqual({ page: 1, size: 20 });
      expect(pager.hasPrev.value).toBe(false);
      expect(pager.hasNext.value).toBe(false);
    });

    it("resolve updates page/size/total and computes hasNext/hasPrev", () => {
      const pager = scope.run(() => createOffsetPager({}, hooks))!;
      pager.resolve({ page: 3, size: 50, total: 200 });
      expect(pager.request.value).toEqual({ page: 3, size: 50 });
      expect(pager.hasNext.value).toBe(true);
      expect(pager.hasPrev.value).toBe(true);
    });

    it("next/prev/goto/setSize trigger navigation and respect bounds", () => {
      const pager = scope.run(() => createOffsetPager({}, hooks))!;
      pager.resolve({ page: 2, size: 20, total: 100 });
      pager.prev!();
      expect(hooks.onNavigate).toHaveBeenCalled();
      expect(pager.request.value.page).toBe(1);
      pager.prev!();
      expect(pager.request.value.page).toBe(1);

      pager.next!();
      expect(pager.request.value.page).toBe(2);
      pager.goto!(3);
      expect(pager.request.value.page).toBe(3);
      pager.setSize!(100);
      expect(pager.request.value.size).toBe(100);
      expect(pager.request.value.page).toBe(1);
    });

    it("goto clamps to valid range without step-back", () => {
      const pager = scope.run(() => createOffsetPager({}, hooks))!;
      pager.resolve({ page: 1, size: 20, total: 100 });
      hooks.onNavigate.mockClear();

      pager.goto!(999);
      expect(pager.request.value.page).toBe(5);
      expect(hooks.onNavigate).toHaveBeenCalledTimes(1);

      // Illegal input keeps the current page (see the dedicated contract test).
      pager.goto!(0);
      expect(pager.request.value.page).toBe(5);
      expect(hooks.onNavigate).toHaveBeenCalledTimes(1);
    });

    it("reload returns to the first page", () => {
      const pager = scope.run(() => createOffsetPager({}, hooks))!;
      pager.resolve({ page: 4, size: 20, total: 200 });
      pager.reload();
      expect(pager.request.value.page).toBe(1);
      expect(hooks.onNavigate).toHaveBeenCalled();
    });

    it("offset has no footer renderer", () => {
      const pager = scope.run(() => createOffsetPager({}, hooks))!;
      expect(pager.footer).toBeUndefined();
    });

    it("pagination contract: size picker, quick jumper, display order", () => {
      const pager = scope.run(() => createOffsetPager({}, hooks))!;
      const config = paginationOf(pager);

      expect(config.showSizePicker).toBe(true);
      expect(config.showQuickJumper).toBe(true);
      expect(config.pageSizes).toEqual([20, 50, 100]);
      expect(config.displayOrder).toEqual(["pages", "size-picker", "quick-jumper"]);
    });

    it("custom size / pageSizes apply, copies isolated", () => {
      const pager = scope.run(() => createOffsetPager({ size: 10, pageSizes: [10, 30] }, hooks))!;
      const config = paginationOf(pager);

      expect(pager.request.value.size).toBe(10);
      expect(config.pageSizes).toEqual([10, 30]);

      // Each recompute expands a fresh copy from the frozen source: pollution cannot leak.
      config.pageSizes!.push(999);
      pager.goto!(2);
      expect(paginationOf(pager).pageSizes).toEqual([10, 30]);
    });

    it("pagination follows page / pageSize / itemCount", () => {
      const pager = scope.run(() => createOffsetPager({}, hooks))!;
      pager.resolve({ page: 3, size: 50, total: 200 });
      const config = paginationOf(pager);

      expect(config.page).toBe(3);
      expect(config.pageSize).toBe(50);
      expect(config.itemCount).toBe(200);
    });

    it("suffix renders count with total fallback 0", () => {
      const pager = scope.run(() => createOffsetPager({}, hooks))!;
      const suffix = paginationOf(pager).suffix as (info: PaginationInfo) => unknown;
      const text = (vnode: unknown): string => String((vnode as { children: unknown }).children);

      expect(text(suffix({ startIndex: 1, endIndex: 20, itemCount: 137 } as PaginationInfo))).toBe(
        "cmp.tableView.count",
      );
      expect(text(suffix({ startIndex: 0, endIndex: 0, itemCount: undefined } as PaginationInfo))).toBe(
        "cmp.tableView.count",
      );
    });

    it("total=0 -> no next page", () => {
      const pager = scope.run(() => createOffsetPager({}, hooks))!;
      pager.resolve({ page: 1, size: 20, total: 0 });
      expect(pager.hasNext.value).toBe(false);

      pager.next();
      expect(pager.request.value.page).toBe(1);
      expect(hooks.onNavigate).not.toHaveBeenCalled();
    });

    it("next on last page changes nothing", () => {
      const pager = scope.run(() => createOffsetPager({}, hooks))!;
      pager.resolve({ page: 5, size: 20, total: 100 });
      expect(pager.hasNext.value).toBe(false);

      pager.next();
      expect(pager.request.value.page).toBe(5);
      expect(hooks.onNavigate).not.toHaveBeenCalled();
    });

    it("goto rejects out-of-range page (<1)", () => {
      const pager = scope.run(() => createOffsetPager({}, hooks))!;
      pager.resolve({ page: 3, size: 20, total: 100 });

      pager.goto!(0);
      expect(pager.request.value.page).toBe(3);
      pager.goto!(-2);
      expect(pager.request.value.page).toBe(3);
      expect(hooks.onNavigate).not.toHaveBeenCalled();

      pager.goto!(1);
      expect(pager.request.value.page).toBe(1);
      expect(hooks.onNavigate).toHaveBeenCalledTimes(1);
    });

    it("busy disables pagination prefix refresh button", () => {
      const pager = scope.run(() => createOffsetPager({}, hooks))!;
      hooks.busy.value = true;

      const prefix = paginationOf(pager).prefix as (info: PaginationInfo) => unknown;
      const vnode = prefix({} as PaginationInfo) as { props: Record<string, unknown> };
      expect(vnode.props.disabled).toBe(true);
    });
  });

  describe("cursor pager", () => {
    it("walks a cursor stack via next/prev", () => {
      const hooks = makeHooks();
      const pager = createLcCursorPager({}, hooks);
      expect(pager.kind).toBe("cursor");
      expect(pager.request.value).toEqual({ after: null, size: 50 });
      expect(pager.hasPrev.value).toBe(false);
      expect(pager.hasNext.value).toBe(false);

      pager.resolve({ nextAfter: "a", count: 50 });
      expect(pager.hasNext.value).toBe(true);
      expect(pager.loadedCount?.value).toBe(50);

      pager.next!();
      expect(hooks.onNavigate).toHaveBeenCalled();
      expect(pager.request.value.after).toBe("a");
      expect(pager.hasPrev.value).toBe(true);

      pager.prev!();
      expect(pager.request.value.after).toBe(null);
      expect(pager.hasPrev.value).toBe(false);

      pager.reload();
      expect(pager.request.value.after).toBe(null);
    });

    it("cursor uses LcCursorPager footer, disables NDataTable pagination", () => {
      const pager = createLcCursorPager({}, makeHooks());
      expect(pager.footer).toBe(LcCursorPager);
      expect(pager.pagination.value).toBe(false);
    });

    it("multi-level cursor stack: prev walks back to start", () => {
      const pager = createLcCursorPager({}, makeHooks());

      pager.resolve({ nextAfter: "a", count: 50 });
      pager.next();
      pager.resolve({ nextAfter: "b", count: 50 });
      pager.next();
      pager.resolve({ nextAfter: "c", count: 50 });
      pager.next();
      expect(pager.request.value.after).toBe("c");
      expect(pager.hasPrev.value).toBe(true);

      pager.prev();
      expect(pager.request.value.after).toBe("b");
      pager.prev();
      expect(pager.request.value.after).toBe("a");
      pager.prev();
      expect(pager.request.value.after).toBe(null);
      expect(pager.hasPrev.value).toBe(false);
    });

    it("nextAfter=null -> at end, next does nothing", () => {
      const hooks = makeHooks();
      const pager = createLcCursorPager({}, hooks);
      pager.resolve({ nextAfter: null, count: 7 });
      expect(pager.hasNext.value).toBe(false);
      expect(pager.loadedCount?.value).toBe(7);

      pager.next();
      expect(hooks.onNavigate).not.toHaveBeenCalled();
    });

    it("loaded count accumulates, prev restores, reload resets", () => {
      const pager = createLcCursorPager({}, makeHooks());
      expect(pager.loadedCount?.value).toBe(0);

      pager.resolve({ nextAfter: "a", count: 50 });
      expect(pager.loadedCount?.value).toBe(50);

      pager.next();
      pager.resolve({ nextAfter: "b", count: 50 });
      expect(pager.loadedCount?.value).toBe(100);

      pager.next();
      pager.resolve({ nextAfter: null, count: 7 });
      expect(pager.loadedCount?.value).toBe(107);

      pager.prev();
      expect(pager.loadedCount?.value).toBe(100);

      pager.prev();
      expect(pager.loadedCount?.value).toBe(50);

      pager.reload();
      expect(pager.loadedCount?.value).toBe(0);
    });

    it("prev restores that page's cursor", () => {
      const pager = createLcCursorPager({}, makeHooks());
      pager.resolve({ nextAfter: "a", count: 50 });
      pager.next();
      pager.resolve({ nextAfter: "b", count: 50 });
      pager.next();
      pager.resolve({ nextAfter: "c", count: 50 });

      pager.prev();
      expect(pager.request.value.after).toBe("a");
      expect(pager.hasNext.value).toBe(true);

      pager.next();
      expect(pager.request.value.after).toBe("b");
    });

    it("reload clears cursor stack", () => {
      const pager = createLcCursorPager({}, makeHooks());
      pager.resolve({ nextAfter: "a", count: 50 });
      pager.next();
      expect(pager.hasPrev.value).toBe(true);

      pager.reload();
      expect(pager.request.value.after).toBe(null);
      expect(pager.hasPrev.value).toBe(false);
    });

    it("prev on empty stack is a no-op", () => {
      const hooks = makeHooks();
      const pager = createLcCursorPager({}, hooks);
      pager.prev();

      expect(pager.request.value.after).toBe(null);
      expect(hooks.onNavigate).not.toHaveBeenCalled();
    });

    it("custom size applies", () => {
      const pager = createLcCursorPager({ size: 10 }, makeHooks());
      expect(pager.request.value.size).toBe(10);
    });
  });

  describe("createLcCursorPager append mode", () => {
    it("uses LcCursorLoadMore footer, exposes loadMore, no prev/next", () => {
      const hooks = makeHooks();
      const pager = createLcCursorPager({ size: 50 }, hooks, "append");
      expect(pager.footer).toBe(LcCursorLoadMore);
      expect(typeof pager.loadMore).toBe("function");
      expect(pager.hasPrev.value).toBe(false);
      expect(pager.hasNext.value).toBe(false);
      expect(pager.loadedCount?.value).toBe(0);

      pager.resolve({ nextAfter: "a", count: 10 });
      expect(pager.hasNext.value).toBe(true);
      expect(pager.loadedCount?.value).toBe(10);

      pager.loadMore!();
      expect(pager.request.value.after).toBe("a");
      expect(hooks.onNavigate).toHaveBeenCalledTimes(1);

      pager.resolve({ nextAfter: "b", count: 5 });
      expect(pager.loadedCount?.value).toBe(15);

      pager.loadMore!();
      expect(hooks.onNavigate).toHaveBeenCalledTimes(2);
      expect(pager.request.value.after).toBe("b");

      pager.resolve({ nextAfter: null, count: 3 });
      expect(pager.hasNext.value).toBe(false);
      expect(pager.loadedCount?.value).toBe(18);
    });

    it("loadMore guarded by busy and hasNext", () => {
      const hooks = makeHooks();
      const pager = createLcCursorPager({ size: 50 }, hooks, "append");
      pager.resolve({ nextAfter: "a", count: 1 });

      hooks.busy.value = true;
      pager.loadMore!();
      expect(hooks.onNavigate).not.toHaveBeenCalled();

      hooks.busy.value = false;
      pager.resolve({ nextAfter: null, count: 0 });
      pager.loadMore!();
      expect(hooks.onNavigate).not.toHaveBeenCalled();
    });

    it("prev/next are no-op", () => {
      const hooks = makeHooks();
      const pager = createLcCursorPager({ size: 50 }, hooks, "append");
      pager.resolve({ nextAfter: "a", count: 1 });
      pager.prev!();
      pager.next!();
      expect(hooks.onNavigate).not.toHaveBeenCalled();
    });

    it("refresh/reload resets to top and clears count", () => {
      const hooks = makeHooks();
      const pager = createLcCursorPager({ size: 50 }, hooks, "append");
      pager.resolve({ nextAfter: "a", count: 10 });
      pager.loadMore!();
      expect(pager.request.value.after).toBe("a");
      expect(pager.loadedCount?.value).toBe(10);

      pager.refresh();
      expect(pager.request.value.after).toBeNull();
      expect(pager.hasNext.value).toBe(false);
      expect(pager.loadedCount?.value).toBe(0);
      expect(hooks.onNavigate).toHaveBeenCalledTimes(2);
    });
  });

  describe("list pager", () => {
    it("is a no-op pager with an empty request", () => {
      const hooks = makeHooks();
      const pager = createListPager(hooks);
      expect(pager.kind).toBe("list");
      expect(pager.request.value).toEqual({});
      expect(pager.hasPrev.value).toBe(false);
      expect(pager.hasNext.value).toBe(false);
      pager.reload();
      expect(hooks.onNavigate).toHaveBeenCalled();
    });

    it("list pager disables pagination and footer", () => {
      const pager = createListPager(makeHooks());
      expect(pager.pagination.value).toBe(false);
      expect(pager.footer).toBeUndefined();
    });

    it("prev / next / resolve are no-ops", () => {
      const hooks = makeHooks();
      const pager = createListPager(hooks);

      pager.prev();
      pager.next();
      pager.resolve(undefined);

      expect(hooks.onNavigate).not.toHaveBeenCalled();
      expect(pager.request.value).toEqual({});
    });
  });
});
