/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { AppError } from "@/shared/contract";

// Required fields only: no severity/channel defaults.
export function fakeAppError(overrides: Partial<AppError> = {}): AppError {
  return {
    code: "ERR",
    message: "error",
    domain: "business",
    ...overrides,
  };
}

export function asAppError(err: object): AppError {
  return err as unknown as AppError;
}
