/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { DataTableSortOrder } from "naive-ui";
import type { ComputedRef, InjectionKey, Ref } from "vue";
import { computed, nextTick, onScopeDispose, ref, shallowRef, watch } from "vue";
import type { LocationQuery } from "vue-router";
import { useRoute, useRouter } from "vue-router";
import type { CursorNav, CursorReq, ListNav, ListReq, OffsetNav, OffsetReq, Pager } from "./pager";
import { createLcCursorPager, createListPager, createOffsetPager } from "./pager";
import type { FetchState } from "@/shared/composables/useFetch";
import { readyData, useFetch } from "@/shared/composables/useFetch";
import type { AppError, Pageable, Page as PageType, Source } from "@/shared/contract";
import { isDefaultValue } from "@/shared/utils/filter";
import { logger } from "@/shared/utils/logger";
import {
  mergeQueryPatch,
  readNavQuery,
  readSortQuery,
  sameQuery,
  sortOrderFromWire,
  sortToQuery,
  writeNavQuery,
  writeSortQuery,
} from "./urlSync";

export interface FilterFieldDef<V> {
  init: V;
  toWire: (v: V) => unknown;
}

function isEmptyValue(value: unknown): boolean {
  return value === "" || value === null || value === undefined || (Array.isArray(value) && value.length === 0);
}

export function defaultToWire(value: unknown): unknown {
  return isEmptyValue(value) ? undefined : value;
}

export function isFilterFieldDef(v: unknown): v is FilterFieldDef<unknown> {
  return typeof v === "object" && v !== null && "init" in v && "toWire" in v;
}

export function normalizeFilters(
  raw: Record<string, unknown> | undefined,
  overrides?: Record<string, unknown>,
): Record<string, FilterFieldDef<unknown>> {
  const out: Record<string, FilterFieldDef<unknown>> = {};
  if (raw) {
    for (const key of Object.keys(raw)) {
      const value = raw[key];
      const overridden = overrides !== undefined && key in overrides;
      const init = overridden ? overrides?.[key] : undefined;
      if (isFilterFieldDef(value)) {
        out[key] = overridden ? { ...value, init } : value;
      } else {
        out[key] = { init: overridden ? init : value, toWire: defaultToWire };
      }
    }
  }
  return out;
}

export function useFilterBar<const T extends object>(def: { [K in keyof T]: FilterFieldDef<T[K]> }) {
  const entries = Object.entries(def) as Array<[string, FilterFieldDef<unknown>]>;
  const model = reactive({} as T);
  const raw = model as Record<string, unknown>;
  const getField = (name: string): unknown => raw[name];
  const setField = (name: string, value: unknown): void => {
    raw[name] = value;
  };

  for (const [name, field] of entries) {
    setField(name, field.init);
  }

  const wire: ComputedRef<Record<string, unknown>> = computed(() => {
    const out: Record<string, unknown> = {};
    for (const [name, field] of entries) {
      const wireValue = field.toWire(getField(name));
      if (wireValue !== undefined) {
        out[name] = wireValue;
      }
    }
    return out;
  });

  const active = computed(() => entries.some(([name, field]) => !isDefaultValue(getField(name), field.init)));

  function clear() {
    for (const [name, field] of entries) {
      setField(name, field.init);
    }
  }

  return { model, wire, active, clear };
}

export type { CursorNav, CursorReq, ListNav, ListReq, OffsetNav, OffsetReq, Pager } from "./pager";

export type TableRowKey = string | number;

export interface TableSortState {
  columnKey?: string | number;
  order?: DataTableSortOrder | false;
}

export interface TableSortQuery {
  key: string;
  order: "asc" | "desc";
}

export interface TableResult<TRow, N> {
  rows: TRow[];
  nav: N;
}

export interface TableFetchQuery<F, Req> {
  nav: Req;
  filter: Partial<F>;
  sort?: TableSortQuery;
  signal?: AbortSignal;
}

export type TableFilterValue<V> = V | null | FilterFieldDef<V | null>;

export interface TableUrlCodec<F> {
  read: (query: LocationQuery) => Partial<F>;
  write: (filter: F) => Record<string, string | undefined>;
  /** Offset tables only: persist page/size alongside filters and sort. */
  nav?: boolean;
}

export interface TableSourceConfig<TRow, F = Record<string, unknown>, N = unknown, Req = unknown> {
  filters?: { [K in keyof F]?: TableFilterValue<F[K]> };
  fetch: (q: TableFetchQuery<F, Req>) => Source<TableResult<TRow, N>>;
  rowKey?: keyof TRow | ((row: TRow, index: number) => TableRowKey);
  initialSize?: number;
  initialSort?: string[];
  initialOrder?: "asc" | "desc";
  filterDebounce?: number;
  pageSizes?: number[];
  url?: TableUrlCodec<F>;
  /** Cursor only: keep every fetched slice (accumulate) instead of replacing, with a "load more" pager. */
  append?: boolean;
  makePager: (hooks: { refresh: () => void; busy: Ref<boolean>; onNavigate: () => void }) => Pager<N, Req>;
  onLoaded?: (page: TableResult<TRow, N>, query: TableFetchQuery<F, Req>) => void;
  onError?: (error: AppError, query: TableFetchQuery<F, Req>) => void;
}

export interface TableSource<TRow, F = Record<string, unknown>> {
  readonly rows: Readonly<Ref<readonly TRow[]>>;
  readonly state: Readonly<Ref<FetchState<TableResult<TRow, unknown>>>>;
  readonly error: Readonly<Ref<AppError | undefined>>;
  readonly sortState: Readonly<Ref<TableSortState>>;
  readonly rowKey: keyof TRow | ((row: TRow, index: number) => TableRowKey) | undefined;
  readonly getRowKey: (row: TRow, index: number) => TableRowKey;
  readonly isInitialLoading: Readonly<Ref<boolean>>;
  readonly isRefreshing: Readonly<Ref<boolean>>;
  readonly isError: Readonly<Ref<boolean>>;
  readonly isReady: Readonly<Ref<boolean>>;
  readonly filters: F;
  readonly wire: ComputedRef<Record<string, unknown>>;
  readonly active: Readonly<Ref<boolean>>;
  setFilter: (patch: Partial<F>) => void;
  clearFilter: () => void;
  filterActive: (name: keyof F) => boolean;
  reload: () => void;
  refresh: () => Promise<unknown>;
  setSort: (name: string | number, order: "asc" | "desc") => void;
  clearSort: () => void;
  readonly pager: Pager<unknown, unknown>;
  retry: () => void;
  getRows: () => readonly TRow[];
  gotoPage?: (page: number) => void;
  nextPage?: () => void;
  prevPage?: () => void;
  setPageSize?: (size: number) => void;
}

function maybeRoute() {
  try {
    const route = useRoute();
    return route?.query ? route : undefined;
  } catch {
    return undefined;
  }
}

function maybeRouter() {
  try {
    return useRouter() ?? undefined;
  } catch {
    return undefined;
  }
}

export function useTableSource<TRow, F = Record<string, unknown>, N = unknown, Req = unknown>(
  config: TableSourceConfig<TRow, F, N, Req>,
): TableSource<TRow, F> {
  const busy = ref(false);
  const route = config.url ? maybeRoute() : undefined;
  const router = config.url ? maybeRouter() : undefined;
  const initialQuery = route?.query;

  const rowKey = config.rowKey;
  const getRowKey = (row: TRow, index: number): TableRowKey => {
    if (typeof rowKey === "function") {
      return rowKey(row, index);
    }
    const explicit = row[rowKey as keyof TRow] as unknown as TableRowKey;
    if (explicit != null) {
      return explicit;
    }
    return (row as { id?: string | number }).id ?? `#${index}`;
  };

  // Append mode (cursor only): keep every fetched slice instead of replacing, deduped by row key so a
  // shifting keyset boundary never double-counts a row. `after == null` marks a top/reset fetch.
  const accumulated = shallowRef<readonly TRow[]>([]);

  function dedupeAppend(prev: readonly TRow[], next: readonly TRow[]): TRow[] {
    if (prev.length === 0) {
      return [...next];
    }
    const keys = new Set(prev.map((r, i) => getRowKey(r, i)));
    return [...prev, ...next.filter((r, i) => !keys.has(getRowKey(r, prev.length + i)))];
  }

  const filterDefs = normalizeFilters(
    config.filters,
    config.url && initialQuery ? config.url.read(initialQuery) : undefined,
  );

  const filterBar = useFilterBar(filterDefs as unknown as { [K in keyof F]: FilterFieldDef<F[K]> });

  const initialSort = config.initialSort;
  const defaultSortState: TableSortState = {
    columnKey: initialSort?.[0],
    order: initialSort ? sortOrderFromWire(config.initialOrder ?? "asc") : "ascend",
  };
  const urlSort = initialQuery ? readSortQuery(initialQuery) : undefined;
  const sortState = ref<TableSortState>(
    urlSort ? { columnKey: urlSort.key, order: sortOrderFromWire(urlSort.order) } : defaultSortState,
  );

  let runImpl: (() => Promise<unknown>) | undefined;
  // Lift `busy` synchronously on navigation so a re-entrant `loadMore`/`refresh` in the same tick
  // (before the `watch(loading)` below flips `busy`) is still guarded against a duplicate fetch.
  const hooks = {
    refresh: () => {
      busy.value = true;
      void runImpl?.();
    },
    busy,
    onNavigate: () => {
      busy.value = true;
      void runImpl?.();
    },
  };
  const pager = config.makePager(hooks);
  const initialNav = config.url?.nav && initialQuery ? readNavQuery(initialQuery) : undefined;
  if (initialNav) {
    pager.setSize?.(initialNav.size, { silent: true });
    pager.goto?.(initialNav.page, { silent: true });
  }
  // URL-driven navigation must not be reset to page 1 by the debounced filter/sort reload.
  let preserveNextFetchPage = Boolean(initialNav);
  let reloadTimer: ReturnType<typeof setTimeout> | undefined;

  function reloadSource(): void {
    if (preserveNextFetchPage) {
      preserveNextFetchPage = false;
      hooks.onNavigate();
      return;
    }
    pager.reload();
  }

  function scheduleReload(): void {
    if (reloadTimer) {
      clearTimeout(reloadTimer);
    }
    reloadTimer = setTimeout(() => {
      reloadTimer = undefined;
      void reloadSource();
    }, config.filterDebounce ?? 300);
  }

  onScopeDispose(() => {
    if (reloadTimer) {
      clearTimeout(reloadTimer);
    }
  });

  let lastQuery: TableFetchQuery<F, Req> | undefined;
  // Must recover at most once per emptied page (keyed by nav), never loop stepping back.
  let recoveredFrom: string | null = null;
  const { state, error, run, loading, retry } = useFetch<TableResult<TRow, N>>(
    () => {
      const query: TableFetchQuery<F, Req> = {
        nav: pager.request.value as Req,
        filter: filterBar.wire.value as Partial<F>,
        sort: sortToQuery(sortState.value),
      };
      lastQuery = query;
      return config.fetch(query);
    },
    {
      errorsToCaller: true,
      isEmpty: result => result.rows.length === 0,
      onSuccess: data => {
        if (config.append) {
          // `after == null` is a top/reset fetch (first load, filter change, refresh): replace the slice set.
          // Any non-null cursor advances to an older page and appends, deduped by row key.
          const atTop = (lastQuery?.nav as { after?: unknown } | undefined)?.after == null;
          accumulated.value = atTop ? data.rows : dedupeAppend(accumulated.value, data.rows);
        }
        pager.resolve(data.nav);
        if (lastQuery) {
          config.onLoaded?.(data, lastQuery);
        }
        if (data.rows.length > 0) {
          // A successful page resets the guard, so a later cursor page that empties out can roll back once again.
          recoveredFrom = null;
        }
        if (data.rows.length === 0 && pager.hasPrev.value) {
          const nav = data.nav as { page?: number; size?: number; total?: number } | undefined;
          const navPage = nav?.page;
          const navSize = nav?.size;
          const navTotal = nav?.total;
          if (navPage != null && navSize != null && navSize > 0 && navTotal != null) {
            // Compute the real last page from `total`: stepping back one page at a time would issue one request
            // per page (e.g. 999 → 998 → …). A page within range that still comes back empty is a server-side
            // inconsistency; retrying it would only loop, so leave it to the user.
            const lastPage = Math.max(1, Math.ceil(navTotal / navSize));
            const stalePage = navPage;
            if (stalePage > lastPage) {
              // Deferred: starting a fetch inside this handler would cancel the flight that is still settling.
              void nextTick(() => {
                const current = pager.request.value as { page?: number } | undefined;
                if (current?.page === stalePage) {
                  pager.goto?.(lastPage);
                }
              });
            }
          } else {
            // Cursor pages carry no total: keep the single-step fallback, guarded so it cannot loop.
            const navKey = JSON.stringify(data.nav ?? null);
            if (recoveredFrom !== navKey) {
              recoveredFrom = navKey;
              void nextTick(() => {
                if (pager.hasPrev.value) {
                  pager.prev();
                }
              });
            }
          }
        }
      },
    },
  );
  runImpl = () => run();

  // Contract: a filter change must go through pager.reload() (back to page 1), never run().
  watch(loading, isBusy => (busy.value = isBusy));

  watch(() => filterBar.wire.value, scheduleReload);
  watch(() => sortState.value, scheduleReload, { deep: true });

  watch(error, e => {
    if (e && lastQuery) {
      config.onError?.(e, lastQuery);
    }
  });

  if (config.url && route && router) {
    let lastWritten: ReturnType<typeof mergeQueryPatch> | undefined;

    function applyUrlQuery(query: LocationQuery): void {
      if (!config.url) {
        return;
      }
      for (const [key, def] of Object.entries(filterDefs)) {
        (filterBar.model as Record<string, unknown>)[key] = def.init;
      }
      Object.assign(filterBar.model, config.url.read(query));
      const sort = readSortQuery(query);
      sortState.value = sort ? { columnKey: sort.key, order: sortOrderFromWire(sort.order) } : { ...defaultSortState };
      if (config.url.nav) {
        const nav = readNavQuery(query);
        preserveNextFetchPage = true;
        pager.setSize?.(nav?.size ?? config.initialSize ?? 20, { silent: true });
        pager.goto?.(nav?.page ?? 1, { silent: true });
      }
    }

    function writeUrlQuery(): void {
      if (!config.url || !route || !router) {
        return;
      }
      const patch: Record<string, string | undefined> = {
        ...config.url.write(filterBar.model as F),
        ...writeSortQuery(sortState.value),
      };
      if (config.url.nav && reloadTimer == null) {
        Object.assign(patch, writeNavQuery(pager.request.value as OffsetReq));
      }
      const next = mergeQueryPatch(route.query, patch);
      if (sameQuery(route.query, next)) {
        return;
      }
      lastWritten = next;
      router.replace({ path: route.path, query: next }).catch(() => {});
    }

    watch([() => filterBar.wire.value, () => sortState.value, () => pager.request.value], writeUrlQuery, {
      deep: true,
    });
    watch(
      () => route.query,
      query => {
        if (lastWritten && sameQuery(query, lastWritten)) {
          return;
        }
        applyUrlQuery(query);
        lastWritten = mergeQueryPatch(query, {});
      },
      { deep: true },
    );
  }

  const rows = computed<readonly TRow[]>(() => {
    if (config.append) {
      return accumulated.value;
    }
    const current = state.value;
    switch (current.kind) {
      case "success":
      case "empty":
      case "refreshing":
      case "error":
        return current.data?.rows ?? [];
      default:
        return [];
    }
  });

  const isInitialLoading = computed(() => state.value.kind === "loading");
  const isRefreshing = computed(() => state.value.kind === "refreshing");
  const isError = computed(() => state.value.kind === "error");
  const isReady = computed(() => readyData(state.value) !== undefined);

  function setSort(name: string | number, order: "asc" | "desc") {
    sortState.value = { columnKey: name, order: sortOrderFromWire(order) };
    pager.reload();
  }

  function clearSort() {
    sortState.value = { columnKey: undefined, order: undefined };
    pager.reload();
  }

  function setFilter(patch: Partial<F>) {
    Object.assign(filterBar.model as Record<string, unknown>, patch as Record<string, unknown>);
  }

  function clearFilter() {
    filterBar.clear();
  }

  function filterActive(name: keyof F): boolean {
    const def = filterDefs[name as string];
    if (import.meta.env.DEV && !def) {
      logger.warn(
        "table",
        `filterActive("${String(name)}") has no matching filter definition; outline stays inactive.`,
      );
    }
    const value = (filterBar.model as Record<string, unknown>)[name as string];
    return !isDefaultValue(value, def?.init);
  }

  return {
    rows: rows as Readonly<Ref<readonly TRow[]>>,
    state: state as Readonly<Ref<FetchState<TableResult<TRow, unknown>>>>,
    error: error as Readonly<Ref<AppError | undefined>>,
    sortState: sortState as Readonly<Ref<TableSortState>>,
    rowKey,
    getRowKey,
    isInitialLoading,
    isRefreshing,
    isError,
    isReady,
    filters: filterBar.model as F,
    wire: filterBar.wire,
    active: filterBar.active,
    setFilter,
    clearFilter,
    filterActive,
    reload: reloadSource,
    refresh: () => {
      // Append mode accumulates rows, so "refresh" must reset the cursor to the top and re-accumulate,
      // not re-run the current (already-advanced) cursor page, which would duplicate-append.
      if (config.append) {
        pager.reload();
        return Promise.resolve();
      }
      return run();
    },
    setSort,
    clearSort,
    pager: pager as Pager<unknown, unknown>,
    retry: () => void retry(),
    getRows: () => rows.value,
    gotoPage: pager.goto,
    nextPage: pager.next,
    prevPage: pager.prev,
    setPageSize: pager.setSize,
  };
}

export interface OffsetTableSourceConfig<TRow, F = Record<string, unknown>> {
  filters?: { [K in keyof F]?: TableFilterValue<F[K]> };
  fetch: (q: { page: Pageable; filter: Partial<F>; signal?: AbortSignal }) => Source<PageType<TRow>>;
  rowKey?: keyof TRow | ((row: TRow, index: number) => TableRowKey);
  initialSize?: number;
  initialSort?: string[];
  initialOrder?: "asc" | "desc";
  filterDebounce?: number;
  pageSizes?: number[];
  url?: TableUrlCodec<F>;
  onLoaded?: (page: PageType<TRow>, query: { page: Pageable; filter: Partial<F>; signal?: AbortSignal }) => void;
  onError?: (error: AppError, query: { page: Pageable; filter: Partial<F>; signal?: AbortSignal }) => void;
}

function toPageable(nav: OffsetReq, sort: TableSortQuery | undefined): Pageable {
  return { page: nav.page, size: nav.size, sort: sort ? [sort.key] : undefined, order: sort?.order };
}

export function useOffsetTableSource<TRow, F = Record<string, unknown>>(
  config: OffsetTableSourceConfig<TRow, F>,
): TableSource<TRow, F> {
  return useTableSource<TRow, F, OffsetNav, OffsetReq>({
    filters: config.filters,
    rowKey: config.rowKey,
    initialSize: config.initialSize,
    initialSort: config.initialSort,
    initialOrder: config.initialOrder,
    filterDebounce: config.filterDebounce,
    pageSizes: config.pageSizes,
    url: config.url,
    makePager: hooks => createOffsetPager({ size: config.initialSize, pageSizes: config.pageSizes }, hooks),
    fetch: ({ nav, filter, signal, sort }) =>
      config.fetch({ page: toPageable(nav, sort), filter, signal }).map(page => ({
        rows: page.rows,
        nav: { page: page.meta.page, size: page.meta.size, total: page.meta.total } satisfies OffsetNav,
      })),
    onLoaded: config.onLoaded
      ? (page, query) =>
          config.onLoaded?.(
            {
              rows: page.rows,
              meta: { page: page.nav.page, size: page.nav.size, total: page.nav.total },
            } as PageType<TRow>,
            {
              page: toPageable(query.nav, query.sort),
              filter: query.filter,
              signal: query.signal,
            },
          )
      : undefined,
    onError: config.onError
      ? (error, query) =>
          config.onError?.(error, {
            page: toPageable(query.nav, query.sort),
            filter: query.filter,
            signal: query.signal,
          })
      : undefined,
  });
}

export interface ListTableSourceConfig<TRow, F = Record<string, unknown>> {
  filters?: { [K in keyof F]?: TableFilterValue<F[K]> };
  fetch: (q: { filter: Partial<F>; sort?: TableSortQuery; signal?: AbortSignal }) => Source<TRow[]>;
  rowKey?: keyof TRow | ((row: TRow, index: number) => TableRowKey);
  initialSort?: string[];
  initialOrder?: "asc" | "desc";
  filterDebounce?: number;
  onLoaded?: (rows: TRow[], query: { filter: Partial<F>; sort?: TableSortQuery; signal?: AbortSignal }) => void;
  onError?: (error: AppError, query: { filter: Partial<F>; sort?: TableSortQuery; signal?: AbortSignal }) => void;
}

export function useListTableSource<TRow, F = Record<string, unknown>>(
  config: ListTableSourceConfig<TRow, F>,
): TableSource<TRow, F> {
  return useTableSource<TRow, F, ListNav, ListReq>({
    filters: config.filters,
    rowKey: config.rowKey,
    initialSort: config.initialSort,
    initialOrder: config.initialOrder,
    filterDebounce: config.filterDebounce,
    makePager: hooks => createListPager(hooks),
    fetch: ({ filter, signal, sort }) =>
      config.fetch({ filter, sort, signal }).map(rows => ({ rows, nav: undefined as ListNav })),
    onLoaded: config.onLoaded
      ? (pg, query) =>
          config.onLoaded?.(pg.rows, {
            filter: query.filter,
            sort: query.sort,
            signal: query.signal,
          })
      : undefined,
    onError: config.onError
      ? (err, query) => config.onError?.(err, { filter: query.filter, sort: query.sort, signal: query.signal })
      : undefined,
  });
}

export interface CursorTableSourceConfig<TRow, F = Record<string, unknown>> {
  filters?: { [K in keyof F]?: TableFilterValue<F[K]> };
  fetch: (q: {
    after: string | number | null;
    size: number;
    filter: Partial<F>;
    sort?: TableSortQuery;
    signal?: AbortSignal;
  }) => Source<{ rows: TRow[]; nextAfter?: string | number | null }>;
  rowKey?: keyof TRow | ((row: TRow, index: number) => TableRowKey);
  initialSize?: number;
  initialSort?: string[];
  initialOrder?: "asc" | "desc";
  filterDebounce?: number;
  url?: TableUrlCodec<F>;
  /** Cursor only: keep every fetched slice (accumulate) instead of replacing, with a "load more" pager. */
  append?: boolean;
  onLoaded?: (
    rows: TRow[],
    query: {
      after: string | number | null;
      size: number;
      filter: Partial<F>;
      sort?: TableSortQuery;
      signal?: AbortSignal;
    },
  ) => void;
  onError?: (
    error: AppError,
    query: {
      after: string | number | null;
      size: number;
      filter: Partial<F>;
      sort?: TableSortQuery;
      signal?: AbortSignal;
    },
  ) => void;
}

export function useCursorTableSource<TRow, F = Record<string, unknown>>(
  config: CursorTableSourceConfig<TRow, F>,
): TableSource<TRow, F> {
  return useTableSource<TRow, F, CursorNav, CursorReq>({
    filters: config.filters,
    rowKey: config.rowKey,
    initialSort: config.initialSort,
    initialOrder: config.initialOrder,
    filterDebounce: config.filterDebounce,
    url: config.url,
    append: config.append,
    makePager: hooks => createLcCursorPager({ size: config.initialSize }, hooks, config.append ? "append" : "page"),
    fetch: ({ nav, filter, signal, sort }) =>
      config.fetch({ after: nav.after, size: nav.size, filter, sort, signal }).map(p => {
        const rows = p.rows ?? [];
        return {
          rows,
          nav: { nextAfter: p.nextAfter ?? null, count: rows.length } satisfies CursorNav,
        };
      }),
    onLoaded: config.onLoaded
      ? (pg, query) =>
          config.onLoaded?.(pg.rows, {
            after: query.nav.after,
            size: query.nav.size,
            filter: query.filter,
            sort: query.sort,
            signal: query.signal,
          })
      : undefined,
    onError: config.onError
      ? (err, query) =>
          config.onError?.(err, {
            after: query.nav.after,
            size: query.nav.size,
            filter: query.filter,
            sort: query.sort,
            signal: query.signal,
          })
      : undefined,
  });
}

export interface LcTableToolbarContext {
  source: TableSource<unknown, Record<string, unknown>>;
  filterActive: (name: string) => boolean;
}

export const TABLE_TOOLBAR_KEY: InjectionKey<LcTableToolbarContext> = Symbol("libci-table-toolbar");
