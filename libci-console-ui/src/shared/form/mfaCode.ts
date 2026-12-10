/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { FormModel } from "./useFormModel";
import { useFormModel } from "./useFormModel";
import { requiredArray } from "@/validation";

export const MFA_CODE_LENGTH = 6;

export interface MfaCodeFormModel {
  /** One char per OTP box; joined only when building the payload. */
  code: string[];
}

export function useMfaCodeForm(): FormModel<MfaCodeFormModel> {
  return useFormModel<MfaCodeFormModel>({
    defaultValues: () => ({ code: [] }),
    schema: {
      code: [requiredArray("base.props.verificationCode")],
    },
  });
}
