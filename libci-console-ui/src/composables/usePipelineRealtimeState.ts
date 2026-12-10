/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { MaybeRefOrGetter } from "vue";
import { computed, toValue } from "vue";
import { useRealtimePipelines } from "./useRealtimePipelines";

export function usePipelineRealtimeState(pipelineId: MaybeRefOrGetter<number | null | undefined>) {
  return useRealtimePipelines(
    computed(() => {
      const id = toValue(pipelineId);
      return id == null ? [] : [id];
    }),
  );
}
