/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitea;

import org.febit.libci.platform.common.security.SecretString;

import org.jspecify.annotations.Nullable;

public interface GiteaSubject {

    interface WithRepo {
        String owner();

        String repo();
    }

    String baseUrl();

    @Nullable
    SecretString token();

    default GiteaTokenType tokenType() {
        return GiteaTokenType.ACCESS;
    }
}
