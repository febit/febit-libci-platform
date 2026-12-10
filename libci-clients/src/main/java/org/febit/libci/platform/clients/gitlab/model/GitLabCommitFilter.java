/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitlab.model;

import org.jspecify.annotations.Nullable;

@lombok.Builder(
        builderClassName = "Builder",
        toBuilder = true
)
public record GitLabCommitFilter(
        @Nullable String refName,
        @Nullable String path,
        @Nullable String since,
        @Nullable String until,
        @Nullable Boolean all,
        @Nullable Boolean withStats
) {

    private static final GitLabCommitFilter EMPTY = builder().build();

    public static GitLabCommitFilter empty() {
        return EMPTY;
    }
}
