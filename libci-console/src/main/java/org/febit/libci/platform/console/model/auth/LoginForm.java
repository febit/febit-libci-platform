/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.auth;

import org.febit.libci.platform.common.security.SecretString;
import org.febit.libci.platform.common.validation.FieldLimits;
import org.febit.libci.platform.common.validation.SecretNotBlank;
import org.febit.libci.platform.common.validation.SecretSize;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@lombok.Setter
@lombok.Getter
public class LoginForm {

    @NotBlank
    @Size(max = FieldLimits.MAX_ACCOUNT_NAME_LENGTH)
    private String username;

    @Schema(accessMode = Schema.AccessMode.WRITE_ONLY)
    @SecretNotBlank
    @SecretSize(max = 64)
    private SecretString password;

}
