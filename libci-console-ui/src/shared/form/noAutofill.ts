/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { Ref } from "vue";
import { ref } from "vue";

/** Must go through `input-props`: autofill reads as a user edit and autosave would overwrite the draft. */
export const NO_AUTOFILL_INPUT_PROPS: Record<string, string> = {
  "autocomplete": "off",
  "data-lpignore": "true", // LastPass
  "data-1p-ignore": "true", // 1Password
  "data-bwignore": "true", // Bitwarden
  "data-form-type": "other", // some extensions read this as "not a login form"
};

export const NO_AUTOFILL_PASSWORD_INPUT_PROPS: Record<string, string> = {
  ...NO_AUTOFILL_INPUT_PROPS,
  autocomplete: "new-password",
};

export interface AutofillGuard {
  readonly: Ref<boolean>;
  release: () => void;
}

/** Most reliable anti-autofill: start `readonly` (browsers skip those) and drop it on first focus. */
export function useAutofillGuard(): AutofillGuard {
  const guarded = ref(true);
  return {
    readonly: guarded,
    release: () => {
      guarded.value = false;
    },
  };
}
