/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
export interface ActivityFilterSelection {
  severities: string[] | null;
  outcomes: string[] | null;
  actorTypes: string[] | null;
}

export function mergeActivityFilters(filters: ActivityFilterSelection): string[] {
  return [...(filters.severities ?? []), ...(filters.outcomes ?? []), ...(filters.actorTypes ?? [])];
}

export function pickFromEnum(record: Record<string, unknown>, picked: Set<string>): string[] | null {
  const selected = Object.keys(record).filter(k => picked.has(k));
  return selected.length > 0 ? selected : null;
}
