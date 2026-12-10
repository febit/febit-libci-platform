/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { MaybeRefOrGetter } from "vue";
import { onScopeDispose, toValue, watch } from "vue";
import type { PipelineStateSnapshot } from "@/domain/realtime-state";
import { mergeJobSnapshot, mergePipelineSnapshot } from "@/domain/pipeline";
import { useRuntimeStateStore } from "@/stores/runtimeState";

export function useRealtimePipelines(pipelineIds: MaybeRefOrGetter<readonly number[]>) {
  const runtimeStore = useRuntimeStateStore();
  const liveWatchers = new Map<number, () => void>();

  watch(
    () => toValue(pipelineIds),
    ids => reconcile(ids),
    { immediate: true },
  );

  function reconcile(ids: readonly number[]): void {
    const wanted = new Set(ids);
    for (const pipelineId of wanted) {
      if (!liveWatchers.has(pipelineId)) {
        liveWatchers.set(pipelineId, runtimeStore.holdPipeline(pipelineId));
      }
    }
    // Entries are deleted and may be re-added while iterating, so take a snapshot first.
    // oxlint-disable-next-line unicorn/no-useless-spread -- snapshot copy is intentional
    for (const [pipelineId, stop] of [...liveWatchers]) {
      if (!wanted.has(pipelineId)) {
        stop();
        liveWatchers.delete(pipelineId);
      }
    }
  }

  onScopeDispose(() => {
    for (const [, stop] of liveWatchers) {
      stop();
    }
    liveWatchers.clear();
  });

  function snapshotOf(pipelineId: number): PipelineStateSnapshot | undefined {
    return runtimeStore.snapshotOf(pipelineId);
  }

  return {
    snapshotOf,
    mergePipelineSnapshot,
    mergeJobSnapshot,
  };
}
