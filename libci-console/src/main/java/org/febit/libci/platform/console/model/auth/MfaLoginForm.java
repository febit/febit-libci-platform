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

@lombok.Getter
@lombok.Setter
public class MfaLoginForm {

    @Schema(accessMode = Schema.AccessMode.WRITE_ONLY)
    @SecretNotBlank
    @SecretSize(max = FieldLimits.MAX_AUTH_TOKEN_LENGTH)
    private SecretString mfaToken;

    @Schema(accessMode = Schema.AccessMode.WRITE_ONLY)
    @SecretNotBlank
    @SecretSize(min = 6, max = 6)
    private SecretString code;
}
