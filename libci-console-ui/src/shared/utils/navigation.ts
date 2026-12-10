/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
export const SIGN_IN_PREFIX = "/-/sign-in";

/** Only in-app paths survive: protocol-relative, absolute and sign-in targets yield `null`, so callers fall back. */
export function resolveInAppPath(raw: unknown): string | null {
  // `//host` is protocol-relative and browsers normalize `\` to `/`, so `/\host` leaves the origin too.
  if (typeof raw !== "string" || !raw.startsWith("/") || raw.startsWith("//") || raw.startsWith("/\\")) {
    return null;
  }
  if (raw === SIGN_IN_PREFIX || raw.startsWith(`${SIGN_IN_PREFIX}?`) || raw.startsWith(`${SIGN_IN_PREFIX}#`)) {
    return null;
  }
  return raw;
}
