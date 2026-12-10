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
import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record GitLabCommit(
        @Nullable String id,
        @Nullable String shortId,
        @Nullable String title,
        @Nullable String message,
        @Nullable List<String> parentIds,
        @Nullable String authorName,
        @Nullable String authorEmail,
        @JsonDeserialize(using = InstantLooseDeserializer.class)
        @Nullable Instant authoredDate,
        @Nullable String committerName,
        @Nullable String committerEmail,
        @JsonDeserialize(using = InstantLooseDeserializer.class)
        @Nullable Instant committedDate,
        @JsonDeserialize(using = InstantLooseDeserializer.class)
        @Nullable Instant createdAt,
        @Nullable String webUrl,
        @Nullable GitLabCommitStatusState status,
        @Nullable Stats stats
) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Stats(
            @Nullable Integer additions,
            @Nullable Integer deletions,
            @Nullable Integer total
    ) {
    }
}
