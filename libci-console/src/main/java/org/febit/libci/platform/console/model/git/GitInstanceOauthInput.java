/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.git;

import org.febit.libci.platform.common.security.SecretString;
import org.febit.libci.platform.common.validation.FieldLimits;
import org.febit.libci.platform.common.validation.SecretSize;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

@lombok.Getter
@lombok.Setter
public class GitInstanceOauthInput {

    @Nullable
    @Size(max = FieldLimits.MAX_OAUTH_CLIENT_ID_LENGTH)
    private String clientId;

    @Schema(description = "Plaintext input, stored encrypted; blank keeps the existing secret", accessMode = Schema.AccessMode.WRITE_ONLY)
    @Nullable
    @SecretSize(max = FieldLimits.MAX_CREDENTIAL_SECRET_LENGTH)
    private SecretString clientSecret;
}
