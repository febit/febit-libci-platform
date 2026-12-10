/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */

export interface InlineSaveState {
  canWrite: boolean;
  dirty: boolean;
  saving: boolean;
}

/** `isComposing` must be checked: values are branch names / paths with CJK, so IME Enter would submit a half-composed value. */
export function canSaveOnEnter(event: Pick<KeyboardEvent, "isComposing">, state: InlineSaveState): boolean {
  return !event.isComposing && state.canWrite && state.dirty && !state.saving;
}
