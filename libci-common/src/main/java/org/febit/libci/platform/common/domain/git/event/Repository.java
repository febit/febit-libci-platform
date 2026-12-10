/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.git.event;

import jakarta.validation.constraints.NotNull;
import lombok.extern.jackson.Jacksonized;
import org.jspecify.annotations.Nullable;

@Jacksonized
@lombok.Builder(
        builderClassName = "Builder"
)
public record Repository(
        @NotNull Long id,
        @Nullable String name,
        @NotNull String fullPath,
        @Nullable String url,
        @Nullable String defaultBranch,
        @Nullable RepoVisibility visibility,
        @Nullable String description
) {
}
