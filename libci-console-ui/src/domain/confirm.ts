/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
/** Guard for dangerous actions: after trimming, a case difference, stray space or partial match all fail. */
export function isStrictConfirmMatched(input: string, expected: string): boolean {
  return input.trim() === expected;
}
