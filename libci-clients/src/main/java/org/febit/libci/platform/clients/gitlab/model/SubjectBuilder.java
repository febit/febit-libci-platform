/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitlab.model;

import org.febit.libci.platform.clients.gitlab.GitLabTokenType;
import org.febit.libci.platform.common.security.SecretString;

import org.jspecify.annotations.Nullable;

public interface SubjectBuilder<B extends SubjectBuilder<B>> {

    B tokenType(GitLabTokenType tokenType);

    B token(@Nullable SecretString token);

    default B privateToken(@Nullable SecretString token) {
        return tokenType(GitLabTokenType.PRIVATE)
                .token(token);
    }

    default B jobToken(@Nullable SecretString token) {
        return tokenType(GitLabTokenType.JOB)
                .token(token);
    }

    default B bearerToken(@Nullable SecretString token) {
        return tokenType(GitLabTokenType.BEARER)
                .token(token);
    }
}
