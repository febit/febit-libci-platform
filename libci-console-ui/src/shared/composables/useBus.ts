/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { onScopeDispose } from "vue";

export interface DataChangeEvents {
  space: void;
  project: { id?: number };
}

const buckets = new Map<string, Set<(payload: unknown) => void>>();

function on<K extends keyof DataChangeEvents>(topic: K, action: (payload: DataChangeEvents[K]) => void): void {
  let set = buckets.get(topic as string);
  if (!set) {
    set = new Set();
    buckets.set(topic as string, set);
  }
  const bucket = set;
  const fn = action as (payload: unknown) => void;
  bucket.add(fn);
  // Must run outside a guard: unsubscription relies on onScopeDispose.
  onScopeDispose(() => {
    bucket.delete(fn);
  });
}

export function emit<K extends keyof DataChangeEvents>(
  topic: K,
  ...[payload]: DataChangeEvents[K] extends void ? [] : [payload?: DataChangeEvents[K]]
): void {
  buckets.get(topic as string)?.forEach(fn => fn(payload));
}

export function useBus() {
  return {
    dataChange: { on, emit },
  };
}
