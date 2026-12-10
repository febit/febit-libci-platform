/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.account;

import org.febit.libci.platform.common.domain.account.AccountKind;
import org.febit.libci.platform.common.domain.account.AccountStatus;
import org.febit.libci.platform.common.security.SecretString;
import org.febit.libci.platform.common.validation.FieldLimits;
import org.febit.libci.platform.common.validation.SecretSize;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

@lombok.Getter
@lombok.Setter
public class AccountCreateForm {

    @NotBlank
    @Size(max = FieldLimits.MAX_ACCOUNT_NAME_LENGTH)
    private String username;

    @NotBlank
    @Size(max = FieldLimits.MAX_ACCOUNT_NAME_LENGTH)
    private String displayName;

    @Nullable
    private AccountStatus status;

    @Nullable
    private AccountKind kind;

    @Schema(accessMode = Schema.AccessMode.WRITE_ONLY)
    @Nullable
    @SecretSize(max = 64)
    private SecretString password;
}
