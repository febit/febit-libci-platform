/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.auth;

import org.febit.libci.platform.common.security.SecretString;
import org.febit.libci.platform.common.validation.SecretNotBlank;
import org.febit.libci.platform.common.validation.SecretSize;

import io.swagger.v3.oas.annotations.media.Schema;

@lombok.Setter
@lombok.Getter
public class PasswordChangeForm {

    @Schema(accessMode = Schema.AccessMode.WRITE_ONLY)
    @SecretNotBlank
    @SecretSize(max = 64)
    private SecretString oldPassword;

    @Schema(accessMode = Schema.AccessMode.WRITE_ONLY)
    @SecretNotBlank
    @SecretSize(max = 64)
    private SecretString newPassword;
}
