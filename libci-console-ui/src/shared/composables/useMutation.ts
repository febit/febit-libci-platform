/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { ComputedRef, Ref } from "vue";
import { computed, getCurrentScope, onScopeDispose, ref } from "vue";
import type { AppError } from "@/shared/contract";
import { normalizeError } from "@/shared/http/error";
import { logger } from "@/shared/utils/logger";
import { useFeedback } from "./useFeedback";

/** Observer callbacks must never rewrite the verdict: a throwing `onSuccess` would report a saved row as failed. */
function safely(label: string, run: () => void): void {
  try {
    run();
  } catch (e) {
    logger.error("mutation", `Callback ${label} threw`, e);
  }
}

export type MutationState<TData = unknown> =
  | { kind: "idle" }
  | { kind: "loading" }
  | { kind: "success"; data: TData }
  | { kind: "error"; error: AppError };

export interface MutationOptions<TVars, TData> {
  fieldSink?: (err: AppError) => void;
  onSuccess?: (data: TData, vars: TVars) => void;
  onSettled?: (vars: TVars) => void;
  /** `false` (default): everything except `validation + fieldSink` is notified; `true`: only state.error is set and the caller must render it. */
  errorsToCaller?: boolean;
}

/** Discriminated result: `ok` is the only success signal, so a caller never has to infer it from `undefined`. */
export type MutationResult<TData> = { ok: true; data: TData } | { ok: false; error: AppError };

interface MutationSlot<TData> {
  state: Ref<MutationState<TData>>;
  inFlight: Promise<MutationResult<TData>> | null;
  generation: number;
}

export interface MutationBranch<TVars, TData> {
  key: string;
  readonly state: Readonly<Ref<MutationState<TData>>>;
  readonly error: Readonly<ComputedRef<AppError | undefined>>;
  readonly data: Readonly<ComputedRef<TData | undefined>>;
  readonly loading: Readonly<ComputedRef<boolean>>;
  run: (vars: TVars) => Promise<MutationResult<TData>>;
  reset: () => void;
}

export interface MutationHandle<TVars, TData> {
  readonly state: Readonly<Ref<MutationState<TData>>>;
  readonly error: Readonly<ComputedRef<AppError | undefined>>;
  readonly data: Readonly<ComputedRef<TData | undefined>>;
  readonly loading: Readonly<ComputedRef<boolean>>;
  run: (vars: TVars) => Promise<MutationResult<TData>>;
  reset: () => void;
  withTag: (key: string) => MutationBranch<TVars, TData>;
}

function makeSlotAccessors<TData>(slot: MutationSlot<TData>) {
  const { state } = slot;
  return {
    state,
    error: computed<AppError | undefined>(() => (state.value.kind === "error" ? state.value.error : undefined)),
    data: computed<TData | undefined>(() => (state.value.kind === "success" ? state.value.data : undefined)),
    loading: computed(() => state.value.kind === "loading"),
  };
}

export function useMutation<TVars, TData = unknown>(
  mutator: (vars: TVars) => Promise<TData>,
  opts: MutationOptions<TVars, TData> = {},
): MutationHandle<TVars, TData> {
  const rootSlot: MutationSlot<TData> = {
    state: ref<MutationState<TData>>({ kind: "idle" }) as Ref<MutationState<TData>>,
    inFlight: null,
    generation: 0,
  };
  const root = makeSlotAccessors(rootSlot);
  const tags = new Map<string, MutationBranch<TVars, TData>>();

  function resetSlot(slot: MutationSlot<TData>): void {
    slot.generation += 1;
    slot.state.value = { kind: "idle" };
    slot.inFlight = null;
  }

  function execute(slot: MutationSlot<TData>, vars: TVars): Promise<MutationResult<TData>> {
    const previous = slot.inFlight;
    const generation = slot.generation;
    // Always queue in call order: reusing the in-flight promise would report another call's outcome as this one's.
    const promise = (async () => {
      if (previous) {
        await previous.catch(() => undefined);
      }
      return runMutation(slot, generation, vars);
    })();
    slot.inFlight = promise;
    const clear = () => {
      if (slot.inFlight === promise) {
        slot.inFlight = null;
      }
    };
    void promise.then(clear, clear);
    return promise;
  }

  async function runMutation(
    slot: MutationSlot<TData>,
    generation: number,
    vars: TVars,
  ): Promise<MutationResult<TData>> {
    const current = () => generation === slot.generation;
    if (current()) {
      slot.state.value = { kind: "loading" };
    }
    try {
      const data = await mutator(vars);
      if (!current()) {
        return { ok: true, data };
      }
      slot.state.value = { kind: "success", data };
      safely("onSuccess", () => opts.onSuccess?.(data, vars));
      return { ok: true, data };
    } catch (e) {
      const error = normalizeError(e);
      if (!current()) {
        return { ok: false, error };
      }
      // Dispatch order is contract: validation goes to fieldSink first; the rest toasts unless errorsToCaller.
      if (error.domain === "validation" && opts.fieldSink) {
        safely("fieldSink", () => opts.fieldSink?.(error));
      } else if (!opts.errorsToCaller) {
        safely("notify", () => useFeedback().notify(error));
      }
      slot.state.value = { kind: "error", error };
      return { ok: false, error };
    } finally {
      if (current()) {
        safely("onSettled", () => opts.onSettled?.(vars));
      }
    }
  }

  function withTag(key: string): MutationBranch<TVars, TData> {
    if (!key) {
      throw new Error("[useMutation.withTag] key 必为非空字符串");
    }
    const existing = tags.get(key);
    if (existing) {
      return existing;
    }
    const slot: MutationSlot<TData> = {
      state: ref<MutationState<TData>>({ kind: "idle" }) as Ref<MutationState<TData>>,
      inFlight: null,
      generation: 0,
    };
    const acc = makeSlotAccessors(slot);
    const tag: MutationBranch<TVars, TData> = {
      key,
      state: acc.state,
      error: acc.error,
      data: acc.data,
      loading: acc.loading,
      run: vars => execute(slot, vars),
      reset: () => resetSlot(slot),
    };
    tags.set(key, tag);
    return tag;
  }

  // Guarded: a pinia store setup may have no scope, where onScopeDispose would trigger a Vue warning.
  if (getCurrentScope()) {
    onScopeDispose(() => {
      tags.clear();
      rootSlot.inFlight = null;
    });
  }

  const run = (vars: TVars): Promise<MutationResult<TData>> => execute(rootSlot, vars);

  function reset() {
    resetSlot(rootSlot);
  }

  return {
    state: root.state,
    error: root.error,
    data: root.data,
    loading: root.loading,
    run,
    reset,
    withTag,
  };
}
