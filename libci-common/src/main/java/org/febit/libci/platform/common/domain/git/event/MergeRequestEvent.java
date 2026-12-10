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

@Jacksonized
@lombok.Builder(
        builderClassName = "Builder"
)
public record MergeRequestEvent(
        EventContext context,
        @Nullable Long id,
        @Nullable Long iid,
        @Nullable String title,
        @Nullable String body,
        @Nullable MergeRequestState state,
        @Nullable Boolean draft,
        @NotNull Ref target,
        @NotNull Ref source,
        @Nullable String mergeCommitSha,
        @Nullable String webUrl,
        @Nullable Instant createdAt,
        @Nullable Instant updatedAt,
        @Nullable Instant mergedAt
) implements GitEvent {

    @Override
    public String ref() {
        return target.ref();
    }

    @Nullable
    @Override
    public String commitSha() {
        return switch (context.action()) {
            case MERGE_REQUEST_MERGED -> mergeCommitSha();
            case MERGE_REQUEST_OPENED, MERGE_REQUEST_UPDATED -> source().sha();
            case PUSH, TAG_CREATED, TAG_REMOVED, COMMAND -> null;
        };
    }
}
