/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitlab.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.febit.lang.jackson.deser.InstantLooseDeserializer;
import tools.jackson.databind.annotation.JsonDeserialize;

import org.jspecify.annotations.Nullable;

import java.time.Instant;

@JsonIgnoreProperties(ignoreUnknown = true)
public record GitLabUser(
        @Nullable Long id,
        @Nullable String username,
        @Nullable String name,
        @Nullable GitLabUserState state,
        @Nullable String email,
        @Nullable String avatarUrl,
        @Nullable String webUrl,
        @Nullable Boolean locked,
        @Nullable Boolean bot,
        @JsonDeserialize(using = InstantLooseDeserializer.class)
        @Nullable Instant createdAt
) {
}
