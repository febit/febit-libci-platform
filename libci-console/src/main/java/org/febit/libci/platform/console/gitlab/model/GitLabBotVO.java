/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.gitlab.model;

import org.febit.libci.platform.common.security.SecretString;

import io.swagger.v3.oas.annotations.media.Schema;
import org.jspecify.annotations.Nullable;

import java.time.Instant;

@lombok.Getter
@lombok.Setter
public class GitLabBotVO {

    private String username;

    @Schema(description = "Plaintext project access token; returned only once, at issuance time")
    private SecretString token;

    @Nullable
    private Instant issuedAt;

    @Nullable
    private Instant expiresAt;
}
