/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { Ref } from "vue";
import { computed, ref } from "vue";
import type { AppError } from "@/shared/contract";
import i18n from "@/i18n";
import { useFeedback } from "@/shared/composables/useFeedback";
import { useMutation } from "@/shared/composables/useMutation";
import { resolveErrorMessage } from "@/shared/i18n/errors";

export type PinId = number | string;

export interface PinnedRowsMessages {
  pin: string;
  unpin: string;
  pinLimit: string;
  pinFailed: string;
  reorderFailed: string;
}

export interface PinnedRowsOptions<T extends { id?: PinId | null }, TCtx = void> {
  limit: number;
  /**
   * `ctx` must be the scope captured at the action entry point, so a queued call never reads switched global state.
   */
  list: (ctx: TCtx) => Promise<T[]>;
  /** Submit the full ordered id list (backend rewrite semantics), never a delta. */
  write: (ids: PinId[], ctx: TCtx) => Promise<unknown>;
  messages: PinnedRowsMessages;
}

export function usePinnedRows<T extends { id?: PinId | null }, TCtx = void>(options: PinnedRowsOptions<T, TCtx>) {
  const feedback = useFeedback();

  const rows = ref([]) as Ref<T[]>;
  const loading = ref(false);

  const ids = computed(() => new Set(rows.value.map(r => r.id).filter((id): id is PinId => id != null)));

  function isPinned(id?: PinId | null): boolean {
    return id != null && ids.value.has(id);
  }

  function orderedIds(): PinId[] {
    return rows.value.map(r => r.id).filter((id): id is PinId => id != null);
  }

  type CtxArgs<C> = [C] extends [void] ? [] : [ctx: C];

  function ctxOf(args: unknown[]): TCtx {
    return args[0] as TCtx;
  }

  // Loads can overlap (mount + refresh + a write's reload); only the newest one may write `rows`.
  let loadSeq = 0;

  async function load(...args: CtxArgs<TCtx>): Promise<void> {
    return loadWithCtx(ctxOf(args));
  }

  async function loadWithCtx(ctx: TCtx): Promise<void> {
    const seq = ++loadSeq;
    loading.value = true;
    try {
      const list = await options.list(ctx);
      if (seq !== loadSeq) {
        return;
      }
      rows.value = list;
    } finally {
      if (seq === loadSeq) {
        loading.value = false;
      }
    }
  }

  // One queue for every full-table write: two slots would order among themselves but let a pin and a drag
  // overwrite each other, even though the backend contract replaces the whole list.
  const writeMutation = useMutation<{ ids: PinId[]; ctx: TCtx }, void>(
    async ({ ids: nextIds, ctx }) => {
      await options.write(nextIds, ctx);
    },
    { errorsToCaller: true },
  );

  function failureDetail(err: AppError | undefined): string | undefined {
    return err == null ? undefined : resolveErrorMessage(err.code, err.message);
  }

  async function togglePin(row: T, ...args: CtxArgs<TCtx>): Promise<void> {
    const ctx = ctxOf(args);
    const id = row.id;
    if (id == null) {
      return;
    }

    const pinned = isPinned(id);
    // Limit guard at every entry point, so no path can exceed the limit.
    if (!pinned && rows.value.length >= options.limit) {
      feedback.notify({ kind: "warning", message: i18n.global.t(options.messages.pinLimit, { max: options.limit }) });
      return;
    }

    rows.value = pinned ? rows.value.filter(r => r.id !== id) : [...rows.value, row];
    // Freeze this call's intent now: rows / ctx may have switched before a queued call runs.
    const nextIds = orderedIds();
    const result = await writeMutation.run({ ids: nextIds, ctx });
    if (result.ok) {
      feedback.message({
        kind: "success",
        message: i18n.global.t(pinned ? options.messages.unpin : options.messages.pin),
      });
      return;
    }
    // With errorsToCaller the framework does not toast, so the cause must be surfaced here. Read it from this call's
    // result: the shared slot may already belong to the next queued write.
    feedback.notify({
      kind: "error",
      message: i18n.global.t(options.messages.pinFailed),
      detail: failureDetail(result.error),
    });
    try {
      await loadWithCtx(ctx);
    } catch {
      // Refetch failed: keep the optimistic state and let the user refresh manually, do not clear.
    }
  }

  async function reorder(nextIds: PinId[], ...args: CtxArgs<TCtx>): Promise<void> {
    const ctx = ctxOf(args);
    const clean = nextIds.filter((id): id is PinId => id != null);
    const map = new Map(rows.value.map(r => [r.id, r]));
    rows.value = clean.map(id => map.get(id)).filter((r): r is T => !!r);
    const result = await writeMutation.run({ ids: clean, ctx });
    if (result.ok) {
      return;
    }
    feedback.notify({
      kind: "error",
      message: i18n.global.t(options.messages.reorderFailed),
      detail: failureDetail(result.error),
    });
    try {
      await loadWithCtx(ctx);
    } catch {
      // Refetch failed: keep the optimistic state; the user can refresh manually.
    }
  }

  /** Drops the cache and invalidates an in-flight load; the next load repopulates it. */
  function reset(): void {
    loadSeq += 1;
    rows.value = [];
    loading.value = false;
  }

  return {
    rows,
    loading,
    ids,
    isPinned,
    load,
    togglePin,
    reorder,
    reset,
  };
}
