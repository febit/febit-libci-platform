/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.gitlab.model;

import org.febit.libci.platform.common.security.SecretString;
import org.febit.libci.platform.common.validation.SecretNotBlank;

import io.swagger.v3.oas.annotations.media.Schema;

@lombok.Getter
@lombok.Setter
public class GitLabOAuthTokenExchangeForm {

    @Schema(accessMode = Schema.AccessMode.WRITE_ONLY)
    @SecretNotBlank
    private SecretString code;

    @Schema(accessMode = Schema.AccessMode.WRITE_ONLY)
    @SecretNotBlank
    private SecretString codeVerifier;
}
