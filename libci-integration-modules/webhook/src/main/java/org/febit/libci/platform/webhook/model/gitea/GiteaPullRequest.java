/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.webhook.model.gitea;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.febit.boot.validation.OversizeWarning;
import org.febit.lang.jackson.deser.InstantLooseDeserializer;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonDeserialize;
import tools.jackson.databind.annotation.JsonNaming;

import org.febit.libci.platform.common.domain.git.event.MergeRequestState;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.extern.jackson.Jacksonized;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
@Jacksonized
@lombok.Builder(
        builderClassName = "Builder"
)
public record GiteaPullRequest(
        @NotNull Long id,
        @NotNull Long number,
        @Nullable @Size(max = 255) String title,
        @Nullable @OversizeWarning(warn = 4096, error = 16_384) String body,
        @Nullable @Size(max = 128) String state,
        @Nullable @Size(max = 2048) String htmlUrl,
        @NotNull Boolean merged,
        @Nullable @Size(max = 64) String mergeCommitSha,
        @NotNull Boolean mergeable,
        @NotNull Boolean draft,
        @NotNull Boolean isLocked,
        @NotNull Long comments,
        @Valid @NotNull GiteaPRRef base,
        @Valid @NotNull GiteaPRRef head,
        @Valid @Nullable GiteaUser user,
        @NotNull List<@Valid GiteaUser> assignees,
        @Nullable
        @JsonDeserialize(using = InstantLooseDeserializer.class)
        Instant createdAt,
        @Nullable
        @JsonDeserialize(using = InstantLooseDeserializer.class)
        Instant updatedAt,
        @Nullable
        @JsonDeserialize(using = InstantLooseDeserializer.class)
        Instant closedAt,
        @Nullable
        @JsonDeserialize(using = InstantLooseDeserializer.class)
        Instant mergedAt
) {

    private static final String STATE_OPEN = "open";
    private static final String STATE_CLOSED = "closed";

    /**
     * Gitea reports a merged PR as {@code closed} with a merge timestamp: either signal means merged.
     */
    public boolean isMerged() {
        return Boolean.TRUE.equals(merged) || mergedAt != null;
    }

    public @Nullable MergeRequestState toMergeRequestState() {
        if (isMerged()) {
            return MergeRequestState.MERGED;
        }
        var current = state;
        if (current == null) {
            return null;
        }
        return switch (current) {
            case STATE_OPEN -> MergeRequestState.OPEN;
            case STATE_CLOSED -> MergeRequestState.CLOSED;
            default -> null;
        };
    }
}
