/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitea.model;

import org.jspecify.annotations.Nullable;

@lombok.Builder(
        builderClassName = "Builder",
        toBuilder = true
)
public record GiteaPullRequestFilter(
        @Nullable String baseBranch,
        @Nullable String labels,
        @Nullable Long milestone,
        @Nullable String poster,
        @Nullable String sort
) {

    private static final GiteaPullRequestFilter EMPTY = builder().build();

    public static GiteaPullRequestFilter empty() {
        return EMPTY;
    }
}
