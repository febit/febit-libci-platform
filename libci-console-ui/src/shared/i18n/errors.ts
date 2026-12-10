/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import i18n from "./index";

export function resolveErrorMessage(code: string, fallback: string): string {
  // CLIENT_ERROR's message (a raw JS error) is the only clue: generic copy must never override it.
  if (code === "CLIENT_ERROR" && fallback) {
    return fallback;
  }
  const key = `error.${code}`;
  return i18n.global.te(key) ? (i18n.global.t(key) as string) : fallback;
}
