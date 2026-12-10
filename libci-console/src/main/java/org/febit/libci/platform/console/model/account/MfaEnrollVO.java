/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.account;

import org.febit.libci.platform.common.security.SecretString;

import io.swagger.v3.oas.annotations.media.Schema;

public record MfaEnrollVO(
        @Schema(description = "Returned once at enrollment; the authenticator app derives codes from it")
        SecretString secret,
        String otpauthUri
) {
}
