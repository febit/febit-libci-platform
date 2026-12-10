/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.git;

import org.febit.libci.platform.common.domain.git.GitInstanceOauthCredential;

import io.swagger.v3.oas.annotations.media.Schema;
import org.jspecify.annotations.Nullable;

public record GitInstanceOauthCredentialVO(
        @Nullable String clientId,
        @Schema(description = "System-derived callback URL to register in the Git service")
        @Nullable String redirectUri,
        boolean clientSecretConfigured
) {
    public static GitInstanceOauthCredentialVO of(@Nullable GitInstanceOauthCredential credential,
                                                  @Nullable String redirectUri) {
        return credential == null
                ? new GitInstanceOauthCredentialVO(null, redirectUri, false)
                : new GitInstanceOauthCredentialVO(
                        credential.clientId(),
                        redirectUri,
                        credential.clientSecret() != null
                );
    }
}
