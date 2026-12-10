/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.account;

import org.febit.libci.platform.common.validation.FieldLimits;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@lombok.Getter
@lombok.Setter
public class AccountUpdateForm {

    @NotBlank
    @Size(max = FieldLimits.MAX_ACCOUNT_NAME_LENGTH)
    private String displayName;
}
