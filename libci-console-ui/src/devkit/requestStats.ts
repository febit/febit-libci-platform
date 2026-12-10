/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { computed, reactive } from "vue";

export interface RequestRecord {
  id: number;
  method: string;
  url: string;
  status: number;
  ok: boolean;
  canceled: boolean;
  du: number;
  at: number;
}

export interface EndpointStat {
  key: string;
  count: number;
  errors: number;
  totalMs: number;
}

const MAX_RECORDS = 50;
// URLs carry ids and paging params: aggregate keys are bounded so a long dev session cannot grow forever.
const MAX_ENDPOINTS = 100;

interface RequestStatsState {
  total: number;
  success: number;
  error: number;
  canceled: number;
  inflight: number;
  totalMs: number;
  records: RequestRecord[];
  byEndpoint: Record<string, EndpointStat>;
}

function emptyState(): RequestStatsState {
  return {
    total: 0,
    success: 0,
    error: 0,
    canceled: 0,
    inflight: 0,
    totalMs: 0,
    records: [],
    byEndpoint: {},
  };
}

export const requestStats = reactive<RequestStatsState>(emptyState());

export const avgDurationMs = computed(() =>
  requestStats.total > 0 ? Math.round(requestStats.totalMs / requestStats.total) : 0,
);

export const endpointRanking = computed<EndpointStat[]>(() =>
  Object.values(requestStats.byEndpoint).sort((a, b) => b.count - a.count),
);

let seq = 0;

export function markRequestStart(): void {
  requestStats.inflight += 1;
}

export interface RequestEnd {
  method: string;
  url: string;
  status: number;
  ok: boolean;
  canceled: boolean;
  du: number;
}

export function markRequestEnd(end: RequestEnd): void {
  requestStats.inflight = Math.max(0, requestStats.inflight - 1);
  requestStats.total += 1;
  requestStats.totalMs += end.du;
  if (end.canceled) {
    requestStats.canceled += 1;
  } else if (end.ok) {
    requestStats.success += 1;
  } else {
    requestStats.error += 1;
  }

  const rec: RequestRecord = { id: ++seq, at: Date.now(), ...end };
  requestStats.records.unshift(rec);
  if (requestStats.records.length > MAX_RECORDS) {
    requestStats.records.length = MAX_RECORDS;
  }

  const key = `${end.method} ${end.url}`;
  const stat = (requestStats.byEndpoint[key] ??= { key, count: 0, errors: 0, totalMs: 0 });
  stat.count += 1;
  stat.totalMs += end.du;
  if (!end.ok && !end.canceled) {
    stat.errors += 1;
  }
  if (Object.keys(requestStats.byEndpoint).length > MAX_ENDPOINTS) {
    const leastUsed = Object.entries(requestStats.byEndpoint).sort((a, b) => a[1].count - b[1].count)[0];
    if (leastUsed) {
      delete requestStats.byEndpoint[leastUsed[0]];
    }
  }
}

export function clearRequestStats(): void {
  Object.assign(requestStats, emptyState());
}
