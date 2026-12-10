/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitea.model;

import org.febit.libci.platform.clients.gitea.GiteaTokenType;
import org.febit.libci.platform.common.security.SecretString;

import org.jspecify.annotations.Nullable;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

public interface SubjectBuilder<B extends SubjectBuilder<B>> {

    B tokenType(GiteaTokenType tokenType);

    B token(@Nullable SecretString token);

    default B accessToken(@Nullable SecretString token) {
        return tokenType(GiteaTokenType.ACCESS)
                .token(token);
    }

    default B basicAuth(String username, SecretString password) {
        var encoded = Base64.getEncoder().encodeToString(
                password.prepend(username + ":").reveal().getBytes(StandardCharsets.UTF_8)
        );
        return tokenType(GiteaTokenType.BASIC)
                .token(SecretString.of(encoded));
    }
}
