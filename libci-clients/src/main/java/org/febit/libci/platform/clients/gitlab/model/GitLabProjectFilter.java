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
public record GitLabProjectFilter(
        @Nullable String search,
        @Nullable GitLabVisibility visibility,
        @Nullable Boolean archived,
        @Nullable Boolean owned,
        @Nullable Boolean membership,
        @Nullable Boolean simple
) {

    private static final GitLabProjectFilter EMPTY = builder().build();

    public static GitLabProjectFilter empty() {
        return EMPTY;
    }
}
