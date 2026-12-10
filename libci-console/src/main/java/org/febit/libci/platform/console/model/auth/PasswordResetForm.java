/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.auth;

import org.febit.libci.platform.common.security.SecretString;
import org.febit.libci.platform.common.validation.SecretSize;

import io.swagger.v3.oas.annotations.media.Schema;
import org.jspecify.annotations.Nullable;

@lombok.Setter
@lombok.Getter
public class PasswordResetForm {

    @Schema(
            description = "Empty clears the password; the account cannot sign in by password afterwards",
            accessMode = Schema.AccessMode.WRITE_ONLY
    )
    @Nullable
    @SecretSize(max = 64)
    private SecretString password;
}
