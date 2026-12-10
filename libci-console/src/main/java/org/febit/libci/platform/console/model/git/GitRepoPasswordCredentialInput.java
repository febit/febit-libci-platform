/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.git;

import org.febit.libci.platform.common.security.SecretString;
import org.febit.libci.platform.common.validation.SecretNotBlank;
import org.febit.libci.platform.common.validation.SecretSize;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

import java.time.Instant;

@Schema(description = "Plaintext input; stored encrypted")
@lombok.Getter
@lombok.Setter
public class GitRepoPasswordCredentialInput {

    @NotBlank
    @Size(max = 255)
    private String username;

    @Schema(accessMode = Schema.AccessMode.WRITE_ONLY)
    @SecretNotBlank
    @SecretSize(max = 16_384)
    private SecretString password;

    @Nullable
    private Instant issuedAt;

    @Nullable
    private Instant expiresAt;
}
