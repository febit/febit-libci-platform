/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { PaginationInfo, PaginationProps } from "naive-ui";
import { NButton, NIcon } from "naive-ui";
import type { Component, ComputedRef, Ref } from "vue";
import { computed, h, ref } from "vue";
import { useI18n } from "vue-i18n";
import IconLucideRefreshCw from "~icons/lucide/refresh-cw";
import LoadingDotsFade from "@/shared/components/ui/LoadingDotsFade.vue";
import LcCursorPager from "./LcCursorPager.vue";
import LcCursorLoadMore from "./LcCursorLoadMore.vue";

const NOOP = (): void => {};

export type PagerKind = "offset" | "cursor" | "list";

export interface PagerHooks {
  refresh: () => void;
  busy: Ref<boolean>;
  onNavigate: () => void;
}

export interface Pager<N, Req> {
  readonly kind: PagerKind;
  readonly request: ComputedRef<Req>;
  readonly pagination: ComputedRef<false | PaginationProps>;
  readonly footer: Component | undefined;
  resolve: (payload: N) => void;
  readonly busy: Readonly<Ref<boolean>>;
  readonly hasPrev: Readonly<Ref<boolean>>;
  readonly hasNext: Readonly<Ref<boolean>>;
  prev: () => void;
  next: () => void;
  /** Append mode only: advance the cursor to load the next slice into the accumulated rows. */
  loadMore?: () => void;
  refresh: () => void;
  reload: () => void;
  goto?: (page: number, options?: { silent?: boolean }) => void;
  setSize?: (size: number, options?: { silent?: boolean }) => void;
  readonly loadedCount?: Readonly<Ref<number>>;
}

export interface OffsetNav {
  page: number;
  size: number;
  total: number;
}

export interface OffsetReq {
  page: number;
  size: number;
}

export interface OffsetPagerOptions {
  size?: number;
  pageSizes?: number[];
}

export function createOffsetPager(opts: OffsetPagerOptions, hooks: PagerHooks): Pager<OffsetNav, OffsetReq> {
  const { t } = useI18n();
  const size = ref(opts.size ?? 20);
  const page = ref(1);
  const total = ref(0);
  const pageSizes = Object.freeze(opts.pageSizes ?? [20, 50, 100]);
  const busy = hooks.busy;

  const request = computed<OffsetReq>(() => ({ page: page.value, size: size.value }));
  const hasPrev = computed(() => page.value > 1);
  const hasNext = computed(() => total.value > 0 && page.value < Math.ceil(total.value / size.value));

  const pagination = computed<false | PaginationProps>(() => ({
    page: page.value,
    pageSize: size.value,
    itemCount: total.value,
    showSizePicker: true,
    pageSizes: [...pageSizes],
    showQuickJumper: true,
    displayOrder: ["pages", "size-picker", "quick-jumper"],
    prefix: () => {
      const refreshing = busy.value;
      const btnProps: Record<string, unknown> = {
        size: "small",
        tertiary: true,
        type: "primary",
        disabled: refreshing,
        onClick: hooks.refresh,
      };
      if (refreshing) {
        btnProps["aria-busy"] = true;
      }
      return h(NButton, btnProps, {
        icon: () => h(NIcon, { size: 16 }, { default: () => h(refreshing ? LoadingDotsFade : IconLucideRefreshCw) }),
      });
    },
    suffix: ({ itemCount, startIndex, endIndex }: PaginationInfo) =>
      h(
        "span",
        { class: "libci-table-view__pager-suffix" },
        t("cmp.tableView.count", { start: startIndex, end: endIndex, total: itemCount ?? 0 }),
      ),
  }));

  function resolve(nav: OffsetNav) {
    page.value = nav.page;
    size.value = nav.size;
    total.value = nav.total;
  }

  function reload() {
    page.value = 1;
    hooks.onNavigate();
  }

  function prev() {
    if (hasPrev.value) {
      page.value -= 1;
      hooks.onNavigate();
    }
  }

  function next() {
    if (hasNext.value) {
      page.value += 1;
      hooks.onNavigate();
    }
  }

  function goto(targetPage: number, options?: { silent?: boolean }) {
    // Below 1 is illegal input, not "the first page": keep the current page.
    if (targetPage < 1) {
      return;
    }
    // The quick jumper accepts any number: clamp the upper bound, or an out-of-range page starts the rollback chain.
    // `total === 0` means "not known yet": clamp only against a known total.
    const max = total.value > 0 ? Math.max(1, Math.ceil(total.value / size.value)) : Number.POSITIVE_INFINITY;
    const target = Math.min(targetPage, max);
    if (target !== page.value) {
      page.value = target;
      if (!options?.silent) {
        hooks.onNavigate();
      }
    }
  }

  function setSize(nextSize: number, options?: { silent?: boolean }) {
    size.value = nextSize;
    page.value = 1;
    if (!options?.silent) {
      hooks.onNavigate();
    }
  }

  return {
    kind: "offset",
    request,
    pagination,
    footer: undefined,
    resolve,
    busy,
    hasPrev,
    hasNext,
    prev,
    next,
    refresh: hooks.refresh,
    reload,
    goto,
    setSize,
  };
}

export interface CursorNav {
  nextAfter: string | number | null;
  count: number;
}

export interface CursorReq {
  after: string | number | null;
  size: number;
}

export interface LcCursorPagerOptions {
  size?: number;
}

interface CursorPage {
  after: string | number | null;
  nextAfter: string | number | null;
  count: number;
}

export function createLcCursorPager(
  opts: LcCursorPagerOptions,
  hooks: PagerHooks,
  mode: "page" | "append" = "page",
): Pager<CursorNav, CursorReq> {
  const size = ref(opts.size ?? 50);
  const after = ref<string | number | null>(null);
  const nextAfter = ref<string | number | null>(null);
  const busy = hooks.busy;

  if (mode === "append") {
    const loadedTotal = ref(0);
    const request = computed<CursorReq>(() => ({ after: after.value, size: size.value }));
    const hasPrev = computed(() => false);
    const hasNext = computed(() => nextAfter.value !== null);
    const loadedCount = loadedTotal;

    function resolve(nav: CursorNav) {
      nextAfter.value = nav.nextAfter;
      loadedTotal.value += nav.count;
    }

    function reload() {
      after.value = null;
      nextAfter.value = null;
      loadedTotal.value = 0;
      hooks.onNavigate();
    }

    function loadMore() {
      if (!hasNext.value || busy.value) {
        return;
      }
      after.value = nextAfter.value;
      hooks.onNavigate();
    }

    return {
      kind: "cursor",
      request,
      pagination: computed<false | PaginationProps>(() => false),
      footer: LcCursorLoadMore,
      resolve,
      busy,
      hasPrev,
      hasNext,
      prev: NOOP,
      next: NOOP,
      loadMore,
      refresh: reload,
      reload,
      loadedCount,
    };
  }

  const prevStack = ref<CursorPage[]>([]);
  const currentPageRowCount = ref(0);

  const request = computed<CursorReq>(() => ({ after: after.value, size: size.value }));
  const hasPrev = computed(() => prevStack.value.length > 0);
  const hasNext = computed(() => nextAfter.value !== null);
  const loadedCount = computed(
    () => prevStack.value.reduce((sum, page) => sum + page.count, 0) + currentPageRowCount.value,
  );

  function resolve(nav: CursorNav) {
    nextAfter.value = nav.nextAfter;
    currentPageRowCount.value = nav.count;
  }

  function reload() {
    prevStack.value = [];
    after.value = null;
    nextAfter.value = null;
    currentPageRowCount.value = 0;
    hooks.onNavigate();
  }

  function prev() {
    const page = prevStack.value.pop();
    if (page == null) {
      return;
    }
    after.value = page.after;
    // Must restore (not keep) this page's nextAfter: a deeper cursor would skip pages stepped back over.
    nextAfter.value = page.nextAfter;
    currentPageRowCount.value = page.count;
    hooks.onNavigate();
  }

  function next() {
    if (!hasNext.value) {
      return;
    }
    prevStack.value.push({ after: after.value, nextAfter: nextAfter.value, count: currentPageRowCount.value });
    after.value = nextAfter.value;
    // Zero the count (the new page refills it, else double counting); keep nextAfter so a failed fetch retries it.
    currentPageRowCount.value = 0;
    hooks.onNavigate();
  }

  return {
    kind: "cursor",
    request,
    pagination: computed<false | PaginationProps>(() => false),
    footer: LcCursorPager,
    resolve,
    busy,
    hasPrev,
    hasNext,
    prev,
    next,
    refresh: hooks.refresh,
    reload,
    loadedCount,
  };
}

export type ListNav = void;
export type ListReq = Record<string, never>;

export function createListPager(hooks: PagerHooks): Pager<ListNav, ListReq> {
  const request = computed<ListReq>(() => ({}));
  return {
    kind: "list",
    request,
    pagination: computed<false | PaginationProps>(() => false),
    footer: undefined,
    resolve: NOOP,
    busy: hooks.busy,
    hasPrev: computed(() => false),
    hasNext: computed(() => false),
    prev: NOOP,
    next: NOOP,
    refresh: hooks.refresh,
    reload: () => hooks.onNavigate(),
  };
}
