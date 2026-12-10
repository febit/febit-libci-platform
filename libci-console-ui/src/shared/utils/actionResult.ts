/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */

/**
 * One verdict for every action host (button, popover).
 *
 * <p>`false` is the legacy business-layer failure signal; a mutation result carries its own `ok`. Reading only one of
 * them closes a failed delete as if it succeeded and tells the parent to reload.
 */
export function isActionFailure(result: unknown): boolean {
  if (result === false) {
    return true;
  }
  return typeof result === "object" && result !== null && "ok" in result && (result as { ok: unknown }).ok === false;
}
