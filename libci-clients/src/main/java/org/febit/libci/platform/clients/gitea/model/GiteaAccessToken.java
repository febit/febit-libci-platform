/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitea.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

import org.febit.libci.platform.common.security.SecretString;

import org.jspecify.annotations.Nullable;

import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonIgnoreProperties(ignoreUnknown = true)
public record GiteaAccessToken(
        @Nullable Long id,
        @Nullable String name,
        // Plaintext is returned only on create.
        @JsonProperty("sha1")
        @Nullable SecretString token,
        @Nullable String tokenLastEight,
        @Nullable List<String> scopes,
        @Nullable String createdAt,
        @Nullable String lastUsedAt
) {
}
