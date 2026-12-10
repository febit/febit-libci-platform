/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitea.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Map;

@JsonIgnoreProperties(ignoreUnknown = true)
public record GiteaTeam(
        @Nullable Boolean canCreateOrgRepo,
        @Nullable String description,
        @Nullable Long id,
        @Nullable Boolean includesAllRepositories,
        @Nullable String name,
        @Nullable GiteaOrganization organization,
        @Nullable String permission,
        @Nullable List<String> units,
        @Nullable Map<String, String> unitsMap,
        @Nullable String visibility
) {
}
