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
public record GitLabMergeRequest(
        @Nullable Long id,
        @Nullable Long iid,
        @Nullable Long projectId,
        @Nullable Long sourceProjectId,
        @Nullable Long targetProjectId,
        @Nullable String sourceBranch,
        @Nullable String targetBranch,
        @Nullable String sha,
        @Nullable String title,
        @Nullable GitLabMergeRequestState state,
        @Nullable Boolean draft,
        @Nullable Boolean workInProgress,
        @Nullable GitLabUser author,
        @Nullable GitLabUser assignee,
        @Nullable String webUrl,
        @JsonDeserialize(using = InstantLooseDeserializer.class)
        @Nullable Instant createdAt,
        @JsonDeserialize(using = InstantLooseDeserializer.class)
        @Nullable Instant updatedAt,
        @JsonDeserialize(using = InstantLooseDeserializer.class)
        @Nullable Instant mergedAt,
        @JsonDeserialize(using = InstantLooseDeserializer.class)
        @Nullable Instant closedAt
) {
}
