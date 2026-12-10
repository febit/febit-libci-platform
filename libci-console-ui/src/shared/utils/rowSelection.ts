/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */

export type SelectionKey = string | number;

/**
 * Keeps the selected rows of previous pages while folding in the ones selected on the current page.
 *
 * Offset tables only expose the current page's rows, so a batch action that reads `rows` would silently drop
 * selections made on other pages. Carrying the row objects themselves keeps the count and the payload in sync.
 */
export function mergeRowSelection<TRow>(
  previous: ReadonlyMap<SelectionKey, TRow>,
  checkedKeys: readonly SelectionKey[],
  pageRows: readonly TRow[],
  keyOf: (row: TRow) => SelectionKey | null | undefined,
): Map<SelectionKey, TRow> {
  const checked = new Set(checkedKeys.map(String));
  const next = new Map<SelectionKey, TRow>();
  for (const [key, row] of previous) {
    if (checked.has(String(key))) {
      next.set(key, row);
    }
  }
  for (const row of pageRows) {
    const key = keyOf(row);
    if (key != null && checked.has(String(key)) && !next.has(key)) {
      next.set(key, row);
    }
  }
  return next;
}
