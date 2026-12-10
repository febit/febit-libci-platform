/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
export class RealtimeError extends Error {
  constructor(
    public code: number,
    message: string,
  ) {
    super(message);
    this.name = "RealtimeError";
  }
}
