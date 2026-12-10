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
public record GitLabMergeRequestFilter(
        @Nullable String state,
        @Nullable String sourceBranch,
        @Nullable String targetBranch,
        @Nullable String search
) {

    private static final GitLabMergeRequestFilter EMPTY = builder().build();

    public static GitLabMergeRequestFilter empty() {
        return EMPTY;
    }
}
