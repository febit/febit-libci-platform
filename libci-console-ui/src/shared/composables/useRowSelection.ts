/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { computed, ref } from "vue";

/** Table multi-select: Naive hands back `string | number` keys while the domain works with numeric ids. */
export function useRowSelection() {
  const selected = ref<Set<number>>(new Set());
  const checkedKeys = computed<Array<string | number>>(() => [...selected.value]);

  function onCheckedKeys(keys: Array<string | number>) {
    selected.value = new Set(keys.map(k => Number(k)));
  }

  function clear() {
    selected.value = new Set();
  }

  return { selected, checkedKeys, onCheckedKeys, clear };
}
