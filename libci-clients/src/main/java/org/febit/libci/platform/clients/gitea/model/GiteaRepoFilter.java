/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitea.model;

import com.fasterxml.jackson.annotation.JsonProperty;

import io.swagger.v3.oas.annotations.media.Schema;
import org.jspecify.annotations.Nullable;

@Schema
@lombok.Builder(
        builderClassName = "Builder",
        toBuilder = true
)
public record GiteaRepoFilter(
        @Nullable String q,
        @Nullable Boolean topic,
        @JsonProperty("includeDesc")
        @Nullable Boolean includeDesc,
        @Nullable Long uid,
        @Nullable Long priorityOwnerId,
        @Nullable Long teamId,
        @JsonProperty("starredBy")
        @Nullable Long starredBy,
        @JsonProperty("private")
        @Nullable Boolean includePrivate,
        @Nullable Boolean isPrivate,
        @Nullable Boolean template,
        @Nullable Boolean archived,
        @Nullable String mode,
        @Nullable Boolean exclusive,
        @Nullable String sort,
        @Nullable String order
) {

    private static final GiteaRepoFilter EMPTY = builder().build();

    public static GiteaRepoFilter empty() {
        return EMPTY;
    }
}
