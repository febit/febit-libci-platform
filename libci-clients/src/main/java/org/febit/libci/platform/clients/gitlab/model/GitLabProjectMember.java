/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitlab.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import org.jspecify.annotations.Nullable;

@JsonIgnoreProperties(ignoreUnknown = true)
public record GitLabProjectMember(
        @Nullable Long id,
        @Nullable String username,
        @Nullable String name,
        @Nullable GitLabUserState state,
        @Nullable Integer accessLevel,
        @Nullable String accessLevelDescription,
        @Nullable String avatarUrl,
        @Nullable String webUrl
) {
}
