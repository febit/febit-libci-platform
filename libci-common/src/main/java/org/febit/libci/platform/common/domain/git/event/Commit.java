/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.git.event;

import jakarta.validation.constraints.NotNull;
import lombok.extern.jackson.Jacksonized;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.List;

@Jacksonized
@lombok.Builder(
        builderClassName = "Builder"
)
public record Commit(
        @NotNull String id,
        @Nullable String message,
        @Nullable String url,
        @Nullable CommitAuthor author,
        @Nullable CommitAuthor committer,
        @Nullable Instant timestamp,
        @Nullable List<String> added,
        @Nullable List<String> removed,
        @Nullable List<String> modified
) {
}
