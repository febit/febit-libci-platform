/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitea.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import org.jspecify.annotations.Nullable;

@JsonIgnoreProperties(ignoreUnknown = true)
public record GiteaMilestone(
        @Nullable String closedAt,
        @Nullable Long closedIssues,
        @Nullable String createdAt,
        @Nullable String description,
        @Nullable String dueOn,
        @Nullable Long id,
        @Nullable Long openIssues,
        @Nullable String state,
        @Nullable String title,
        @Nullable String updatedAt
) {
}
