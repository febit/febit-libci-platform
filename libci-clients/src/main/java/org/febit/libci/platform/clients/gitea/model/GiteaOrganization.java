/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitea.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import org.jspecify.annotations.Nullable;

@JsonIgnoreProperties(ignoreUnknown = true)
public record GiteaOrganization(
        @Nullable String avatarUrl,
        @Nullable String description,
        @Nullable String email,
        @Nullable String fullName,
        @Nullable Long id,
        @Nullable String location,
        @Nullable String name,
        @Nullable Boolean repoAdminChangeTeamAccess,
        @Nullable String username,
        @Nullable String visibility,
        @Nullable String website
) {
}
