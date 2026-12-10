/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
export const PAGE_LIMIT = 200;
export const RETRY_MAX = 5;
export const RETRY_BASE_MS = 2000;
// Graceful reconnect delay for server_unavailable: a long fixed interval, not part of the exponential backoff.
export const GRACEFUL_RETRY_DELAY_MS = 10_000;

export const SSE_TIMEOUT_MS = 60_000;
