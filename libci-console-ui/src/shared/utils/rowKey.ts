/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
/**
 * Rows whose fields have no stable id (optional or repeatable values) must be keyed by object identity: an index
 * or a field-based key makes Vue patch the wrong row once the list is reordered or filtered.
 */
export function createRowKey<T extends object>(): (row: T) => number {
  const ids = new WeakMap<T, number>();
  let seq = 0;
  return row => {
    const existing = ids.get(row);
    if (existing !== undefined) {
      return existing;
    }
    const id = seq++;
    ids.set(row, id);
    return id;
  };
}
