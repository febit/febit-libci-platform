/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitlab.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;

import org.febit.libci.platform.common.security.SecretString;

import org.jspecify.annotations.Nullable;

@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonIgnoreProperties(ignoreUnknown = true)
public record GitLabOAuthToken(
        SecretString accessToken,
        String tokenType,
        @Nullable Long expiresIn,
        @Nullable SecretString refreshToken,
        @Nullable Long createdAt,
        @Nullable String scope
) {
}
