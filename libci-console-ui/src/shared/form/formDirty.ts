/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { Ref } from "vue";
import { ref, watch } from "vue";
import { clone, deepEqual, setAtPath, valueAtPath } from "./equality";

export interface DirtyTracker<T> {
  readonly dirty: boolean;
  readonly dirtyFields: ReadonlySet<string>;
  readonly baseline: T;
  isDirty: (path: string) => boolean;
  rebase: (values: T) => void;
  recompute: () => void;
  markClean: () => void;
  markFieldClean: (field: string) => void;
}

export function createDirtyTracker<T extends object>(form: Ref<T>, initial: T): DirtyTracker<T> {
  let baseline = clone(initial);
  const dirtyFields = ref<Set<string>>(new Set());

  function isDirty(path: string): boolean {
    return !deepEqual(valueAtPath(form.value, path), valueAtPath(baseline, path));
  }

  function recompute(): void {
    const next = new Set<string>();
    for (const key of new Set([...Object.keys(form.value), ...Object.keys(baseline)])) {
      if (isDirty(key)) {
        next.add(key);
      }
    }
    dirtyFields.value = next;
  }

  watch(form, recompute, { deep: true });

  function rebase(values: T): void {
    baseline = clone(values);
    recompute();
  }

  function markClean(): void {
    rebase(form.value);
  }

  function markFieldClean(field: string): void {
    // Must deep-copy: a shared reference hides later in-place edits and misses the dirty flag.
    if (isDirty(field)) {
      setAtPath(baseline as Record<string, unknown>, field, clone(valueAtPath(form.value, field)));
    }
    // Synchronously: callers read dirty right after, before the watcher would fire.
    recompute();
  }

  return {
    get dirty() {
      return dirtyFields.value.size > 0;
    },
    get dirtyFields() {
      return dirtyFields.value;
    },
    get baseline() {
      return baseline;
    },
    isDirty,
    rebase,
    recompute,
    markClean,
    markFieldClean,
  };
}
