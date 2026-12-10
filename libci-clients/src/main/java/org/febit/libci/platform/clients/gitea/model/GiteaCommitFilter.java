/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitea.model;

import com.fasterxml.jackson.annotation.JsonProperty;

import org.jspecify.annotations.Nullable;

@lombok.Builder(
        builderClassName = "Builder",
        toBuilder = true
)
public record GiteaCommitFilter(
        @Nullable String sha,
        @Nullable String path,
        @Nullable String since,
        @Nullable String until,
        @Nullable Boolean stat,
        @Nullable Boolean verification,
        @Nullable Boolean files,
        @JsonProperty("not")
        @Nullable String notPath
) {

    private static final GiteaCommitFilter EMPTY = builder().build();

    public static GiteaCommitFilter empty() {
        return EMPTY;
    }
}
