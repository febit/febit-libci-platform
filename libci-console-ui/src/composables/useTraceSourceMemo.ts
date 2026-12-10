/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { Ref } from "vue";
import { computed } from "vue";
import type { TraceSource } from "@/shared/trace/source";

/** Identity must stay stable by (jobId, attempt) across props churn, or viewers resubscribe and duplicate SSE streams. */
export function useTraceSourceMemo(
  jobId: Ref<number | null | undefined>,
  attempt: Ref<number | null | undefined>,
  create: (jobId: number, attempt: number) => TraceSource,
): Ref<TraceSource | null> {
  let cached: TraceSource | null = null;
  let cachedKey = "";
  // The cache slots are memo bookkeeping, not reactive state: writing them must not retrigger the computed.
  return computed(() => {
    const id = jobId.value;
    const current = attempt.value;
    if (id == null || current == null) {
      cached = null;
      cachedKey = "";
      return null;
    }
    const key = `${id}:${current}`;
    if (cached == null || key !== cachedKey) {
      cachedKey = key;
      cached = create(id, current);
    }
    return cached;
  });
}
