/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { Ref } from "vue";
import { readonly, ref } from "vue";
import { useResizeObserver } from "@vueuse/core";

/** Measures the container, not the tracks: `minmax(<minColumnPx>, 1fr)` auto-fill tracks cannot be measured. */
export function useGridColumnCount(
  target: Readonly<Ref<HTMLElement | null>>,
  minColumnPx: number,
  gapPx = 12,
): Readonly<Ref<number>> {
  const columns = ref(1);

  function measure(width: number): void {
    if (width > 0) {
      columns.value = Math.max(1, Math.floor((width + gapPx) / (minColumnPx + gapPx)));
    }
  }

  useResizeObserver(target, entries => {
    measure(entries[0]?.contentRect.width ?? 0);
  });

  return readonly(columns);
}
