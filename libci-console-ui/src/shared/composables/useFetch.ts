/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { ComputedRef, Ref, ShallowRef, WatchSource } from "vue";
import { computed, getCurrentScope, isRef, onMounted, onScopeDispose, ref, shallowRef, watch } from "vue";
import type { AppError, Pageable } from "@/shared/contract";
import type { Source, Subscription } from "@/shared/source";
import { normalizeError, withRetryAction } from "@/shared/http/error";
import { logger } from "@/shared/utils/logger";
import { useFeedback } from "./useFeedback";

export type FetchState<T> =
  | { kind: "idle" }
  | { kind: "loading" }
  | { kind: "refreshing"; data: T }
  | { kind: "success"; data: T }
  | { kind: "empty"; data: T }
  | { kind: "error"; error: AppError; data?: T };

/** Every "is data usable?" check must go through here; includes the stale snapshot while refreshing. */
export function readyData<T>(state: FetchState<T>): T | undefined {
  return state.kind === "success" || state.kind === "empty" || state.kind === "refreshing" ? state.data : undefined;
}

export interface SourceFactory<T> {
  (ctx: { page?: Pageable; query?: string; signal?: AbortSignal }): Source<T>;
}

export interface RefreshOnOptions {
  sources: WatchSource<unknown> | WatchSource<unknown>[];
  deep?: boolean;
  immediate?: boolean;
  enabled?: () => boolean;
}

export type RefreshOn = WatchSource<unknown> | WatchSource<unknown>[] | RefreshOnOptions;

interface Options<T> {
  /** `true`: only state.error is set, the caller must render it — with no renderer nothing is shown at all. */
  errorsToCaller?: boolean;
  isEmpty?: (data: T) => boolean;
  immediate?: boolean;
  refreshOn?: RefreshOn;
  onSuccess?: (data: T) => void;
}

function normalizeRefreshOn(
  refreshOn: RefreshOn,
): Required<Omit<RefreshOnOptions, "sources">> & { sources: RefreshOnOptions["sources"] } {
  if (typeof refreshOn === "object" && !Array.isArray(refreshOn) && !isRef(refreshOn) && "sources" in refreshOn) {
    return {
      sources: refreshOn.sources,
      deep: refreshOn.deep ?? false,
      immediate: refreshOn.immediate ?? true,
      enabled: refreshOn.enabled ?? (() => true),
    };
  }
  return {
    sources: refreshOn,
    deep: false,
    immediate: true,
    enabled: () => true,
  };
}

export interface FetchHandle<T> {
  readonly state: Readonly<Ref<FetchState<T>>>;
  readonly error: Readonly<ComputedRef<AppError | undefined>>;
  readonly loading: Readonly<ComputedRef<boolean>>;
  readonly lastData: Readonly<ShallowRef<T | undefined>>;
  run: (ctx?: Parameters<SourceFactory<T>>[0]) => Promise<T | undefined>;
  retry: () => Promise<T | undefined>;
}

export interface FetchViewState {
  readonly loading: ComputedRef<boolean>;
  readonly failed: ComputedRef<boolean>;
}

/** Widgets keep the last good snapshot on refresh failure: only the first load may show loading / error. */
export function useFetchView<T>(handle: FetchHandle<T>): FetchViewState {
  const pending = computed(() => handle.lastData.value === undefined);
  const loading = computed(() => pending.value && handle.loading.value);
  const failed = computed(() => pending.value && handle.error.value !== undefined);
  return { loading, failed };
}

export function useFetch<T>(factory: SourceFactory<T>, opts: Options<T> = {}): FetchHandle<T> {
  const errorsToCaller = opts.errorsToCaller ?? false;
  const isEmptyData = opts.isEmpty ?? ((d: T) => Array.isArray(d) && (d as unknown[]).length === 0);

  const state = ref<FetchState<T>>({ kind: "idle" }) as Ref<FetchState<T>>;
  const lastData = shallowRef<T | undefined>(undefined);
  let lastCtx: Parameters<SourceFactory<T>>[0] = {};
  let controller: AbortController | null = null;
  let sub: Subscription | null = null;
  // A superseding call or disposal must still resolve the previous Promise (undefined), or waiters hang.
  let settleFlight: ((value: T | undefined) => void) | null = null;
  // No request starts after disposal, so a late debounced reload cannot write into a dead component.
  let disposed = false;

  const error = computed<AppError | undefined>(() => (state.value.kind === "error" ? state.value.error : undefined));
  const loading = computed(() => state.value.kind === "loading" || state.value.kind === "refreshing");

  function toErrorState(err: AppError): FetchState<T> {
    return lastData.value !== undefined
      ? { kind: "error", error: err, data: lastData.value as T }
      : { kind: "error", error: err };
  }

  function localSink(err: AppError) {
    state.value = toErrorState(withRetryAction(err, () => void retry()));
  }

  function globalSink(err: AppError) {
    // State first: a throwing notification layer would otherwise leave the view spinning forever.
    state.value = toErrorState(err);
    try {
      useFeedback().notify(withRetryAction(err, () => void retry()));
    } catch (e) {
      logger.error("use-fetch", "notify threw", e);
    }
  }

  function beginRequest(): AbortSignal {
    settleFlight?.(undefined);
    settleFlight = null;
    controller?.abort();
    sub?.unsubscribe();
    const signal = (controller = new AbortController()).signal;
    state.value =
      lastData.value !== undefined ? { kind: "refreshing", data: lastData.value as T } : { kind: "loading" };
    return signal;
  }

  function follow(src: Source<T>, settle: (value: T | undefined) => void): void {
    const wired = src.present(errorsToCaller ? localSink : globalSink);
    sub = wired.subscribe({
      next: data => {
        lastData.value = data;
        state.value = isEmptyData(data) ? { kind: "empty", data } : { kind: "success", data };
        try {
          opts.onSuccess?.(data);
        } catch (e) {
          // An observer must not break the stream: the data is already committed to state.
          logger.error("use-fetch", "onSuccess threw", e);
        }
        settle(data);
      },
      error: () => settle(undefined),
      // CANCELED / SKIP also complete: without settling, loading would never end.
      complete: () => {
        settle(undefined);
        if (state.value.kind === "loading") {
          state.value = { kind: "idle" };
        } else if (state.value.kind === "refreshing" && lastData.value !== undefined) {
          state.value = { kind: "success", data: lastData.value as T };
        }
      },
    });
  }

  function run(ctx: Parameters<SourceFactory<T>>[0] = lastCtx): Promise<T | undefined> {
    if (disposed) {
      return Promise.resolve(undefined);
    }
    lastCtx = ctx;
    const signal = beginRequest();

    return new Promise<T | undefined>(resolve => {
      let settled = false;
      const settle = (value: T | undefined) => {
        if (settled) {
          return;
        }
        settled = true;
        if (settleFlight === settle) {
          settleFlight = null;
        }
        resolve(value);
      };
      settleFlight = settle;

      let src: Source<T>;
      try {
        src = factory({ ...ctx, signal });
      } catch (e) {
        // A synchronous throw must settle, or state stays loading forever and `void run()` leaks a rejection.
        logger.warn("use-fetch", "Fetcher factory threw", e);
        (errorsToCaller ? localSink : globalSink)(normalizeError(e));
        settle(undefined);
        return;
      }

      follow(src, settle);
    });
  }

  function retry(): Promise<T | undefined> {
    return run(lastCtx);
  }

  if (opts.refreshOn && opts.immediate) {
    logger.warn("use-fetch", "refreshOn and immediate are mutually exclusive; immediate ignored");
  }
  if (opts.refreshOn) {
    const ro = normalizeRefreshOn(opts.refreshOn);
    watch(
      ro.sources,
      () => {
        if (ro.enabled()) {
          void run({});
        }
      },
      { immediate: ro.immediate, deep: ro.deep },
    );
  } else if (opts.immediate) {
    // immediate relies on onMounted: in a scope wait for mount, outside run at once with a dev warning.
    if (getCurrentScope()) {
      onMounted(() => {
        void run({});
      });
    } else {
      logger.warn(
        "use-fetch",
        "immediate has no component context (store, or after a top-level await); running immediately",
      );
      void run({});
    }
  }

  if (getCurrentScope()) {
    onScopeDispose(() => {
      disposed = true;
      settleFlight?.(undefined);
      settleFlight = null;
      controller?.abort();
      sub?.unsubscribe();
    });
  }

  return { state, error, loading, lastData, run, retry };
}
