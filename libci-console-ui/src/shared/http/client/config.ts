/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
export interface TransportConfig {
  baseURL: string;
  timeout: number;
}

// No generic retry knob here: 429 has its own Retry-After path; blind retries of non-idempotent writes duplicate data.
export const transportConfig: TransportConfig = {
  baseURL: "",
  timeout: 30000,
};
