/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
export interface PageSizeQuery {
  size?: number;
}

export interface LimitQuery {
  limit?: number;
}

export interface KeysetPage<T> {
  rows: T[];
  nextAfter?: string | number | null;
}
