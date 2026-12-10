/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
/**
 * Narrow an optional scope value to its value: callers must fail loudly instead of calling the API with null.
 * Pass the error the layer expects (a plain message or a domain error) so callers keep their own failure contract.
 */
export function requireValue<T, E>(value: T | null | undefined, error: string | E): T {
  if (value == null) {
    throw typeof error === "string" ? new Error(error) : error;
  }
  return value;
}
