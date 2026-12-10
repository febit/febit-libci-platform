/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitea.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import org.jspecify.annotations.Nullable;

@JsonIgnoreProperties(ignoreUnknown = true)
public record GiteaUser(
        @Nullable Long id,
        @Nullable String login,
        @Nullable String fullName,
        @Nullable String email,
        @Nullable String avatarUrl,
        @Nullable String htmlUrl,
        @Nullable Boolean isAdmin,
        @Nullable Boolean active,
        @Nullable String visibility,
        @Nullable String language,
        @Nullable String website,
        @Nullable String description,
        @Nullable String created,

        @Nullable Long followersCount,
        @Nullable Long followingCount,
        @Nullable String lastLogin,
        @Nullable String location,
        @Nullable String loginName,
        @Nullable Boolean prohibitLogin,
        @Nullable Boolean restricted,
        @Nullable Long sourceId,
        @Nullable Long starredReposCount
) {
}
