/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
const CONFLICT_CODES: ReadonlySet<string> = new Set([
  "CONSOLE_NAME_CONFLICT",
  "ISSUED_CREDENTIAL_ROTATION_CONFLICT",
  "PERSISTENCE_DB_UNIQUE_CONFLICT",
  "CONSOLE_MEMBER_LAST_OWNER",
]);

export function isConflictError(err: { code: string }): boolean {
  return CONFLICT_CODES.has(err.code);
}

/** Runtime state missing shares the code with a deleted record; only the forced-cancel retry tells them apart. */
export function isRuntimeStateMissing(caught: unknown): boolean {
  if (typeof caught !== "object" || caught == null || !("code" in caught)) {
    return false;
  }
  return (caught as { code: unknown }).code === "LIFECYCLE_PIPELINE_NOT_FOUND";
}
