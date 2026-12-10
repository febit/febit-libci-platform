/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.git;

import org.febit.libci.platform.common.domain.git.GitInstanceAdminCredential;

import org.jspecify.annotations.Nullable;

public record GitInstanceAdminCredentialVO(
        @Nullable String username,
        boolean accessTokenConfigured
) {
    public static GitInstanceAdminCredentialVO of(@Nullable GitInstanceAdminCredential credential) {
        return credential == null
                ? new GitInstanceAdminCredentialVO(null, false)
                : new GitInstanceAdminCredentialVO(credential.username(), credential.accessToken() != null);
    }
}
