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
public record GitLabUserFilter(
        @Nullable String search,
        @Nullable String username,
        @Nullable Boolean active,
        @Nullable Boolean blocked,
        @Nullable Boolean external
) {

    private static final GitLabUserFilter EMPTY = builder().build();

    public static GitLabUserFilter empty() {
        return EMPTY;
    }
}
