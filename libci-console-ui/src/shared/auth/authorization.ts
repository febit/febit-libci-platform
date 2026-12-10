/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
/** Wire format shared by the HTTP `Authorization` header and the realtime `auth` frame; a bare token gets `Bearer `, an existing `Bearer ` / `Fake ` passes through (no doubled prefix). */
export function toAuthorizationValue(token: string): string {
  // Trim and match case-insensitively: " bearer x" / "BEARER x" must not become a doubled prefix.
  const t = token.trim();
  return /^(?:Bearer|Fake)\s/i.test(t) ? t : `Bearer ${t}`;
}
