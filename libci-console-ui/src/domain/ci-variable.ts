/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { CiVariableUpsertForm } from "@/api/schema";

/** Fields needed to decide whether an empty input means "keep the stored secret". */
export interface CiVariableSecretState {
  isMasked?: boolean | null;
  isHidden?: boolean | null;
}

/**
 * The backend treats an omitted `value` as "keep the stored value" and an empty string as a real new value.
 * Masked / hidden variables never return their plaintext, so an empty input on edit must omit the field:
 * sending `""` would either overwrite the secret or fail masked non-empty validation.
 */
export function ciVariableUpsertBody(
  form: CiVariableUpsertForm,
  existing?: CiVariableSecretState | null,
): CiVariableUpsertForm {
  const body: CiVariableUpsertForm = { ...form };
  if (existing && (existing.isMasked || existing.isHidden) && !body.rawValue) {
    delete body.rawValue;
  }
  return body;
}
