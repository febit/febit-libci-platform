/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
/**
 * Page 1 replaces; later pages replace their own slice so a refresh (same page) updates and drops deleted rows.
 * Every other row is kept, and ids are deduped because a shifting dataset can put one row on two pages.
 */
export function mergeOffsetPage<TRow extends { id: string | number }>(
  prev: TRow[],
  next: TRow[],
  page: number,
  size: number,
): TRow[] {
  if (page <= 1) {
    return next;
  }
  const start = Math.max(0, (page - 1) * size);
  const nextIds = new Set(next.map(r => r.id));
  const head = prev.slice(0, start).filter(r => !nextIds.has(r.id));
  const tail = prev.slice(start + size).filter(r => !nextIds.has(r.id));
  return [...head, ...next, ...tail];
}
