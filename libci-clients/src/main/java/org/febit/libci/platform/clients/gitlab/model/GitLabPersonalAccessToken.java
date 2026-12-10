/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitlab.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.febit.lang.jackson.deser.InstantLooseDeserializer;
import tools.jackson.databind.annotation.JsonDeserialize;

import org.febit.libci.platform.common.security.SecretString;

import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record GitLabPersonalAccessToken(
        @Nullable Long id,
        @Nullable String name,
        // Plaintext is returned only on create.
        @Nullable SecretString token,
        @Nullable Boolean revoked,
        @Nullable Long userId,
        @JsonDeserialize(using = InstantLooseDeserializer.class)
        @Nullable Instant createdAt,
        @JsonDeserialize(using = InstantLooseDeserializer.class)
        @Nullable Instant expiresAt,
        @JsonDeserialize(using = InstantLooseDeserializer.class)
        @Nullable Instant lastUsedAt,
        @Nullable List<String> scopes
) {
}
