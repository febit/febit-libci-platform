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
import org.jspecify.annotations.Nullable;

@Schema(description = "Plaintext input; stored encrypted. The private key is parsed to derive its algorithm type; invalid keys are rejected.")
@lombok.Getter
@lombok.Setter
public class GitRepoSshKeyCredentialInput {

    @Schema(accessMode = Schema.AccessMode.WRITE_ONLY)
    @SecretNotBlank
    @SecretSize(max = 16_384)
    private SecretString privateKey;

    @Schema(accessMode = Schema.AccessMode.WRITE_ONLY)
    @Nullable
    @SecretSize(max = 256)
    private SecretString passphrase;
}
