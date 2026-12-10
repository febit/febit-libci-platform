/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */

/** Mirrors backend `GitShas.isCommitId`: full SHA-1 (40) or SHA-256 (64); short shas are not commit ids. */
const COMMIT_SHA = /^(?:[0-9a-f]{40}|[0-9a-f]{64})$/i;

export function isCommitId(value: string): boolean {
  return COMMIT_SHA.test(value);
}

export function toIdList(value: number | number[] | null | undefined): number[] {
  if (value == null) {
    return [];
  }
  return Array.isArray(value) ? value : [value];
}
