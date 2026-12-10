/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitlab;

import org.febit.libci.platform.common.security.SecretString;

import org.jspecify.annotations.Nullable;

public interface GitLabSubject {

    interface WithProject {
        String project();
    }

    String baseUrl();

    @Nullable
    SecretString token();

    default GitLabTokenType tokenType() {
        return GitLabTokenType.PRIVATE;
    }
}
