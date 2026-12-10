/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.webhook.model.gitlab;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.febit.lang.jackson.deser.InstantLooseDeserializer;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonDeserialize;
import tools.jackson.databind.annotation.JsonNaming;

import org.febit.libci.platform.common.domain.git.event.GitEventKind;
import org.febit.libci.platform.common.domain.git.event.MergeRequestState;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.extern.jackson.Jacksonized;
import org.jspecify.annotations.Nullable;

import java.time.Instant;

@JsonIgnoreProperties(ignoreUnknown = true)
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
@Jacksonized
@lombok.Builder(builderClassName = "Builder")
public record GitLabMergeRequestAttributes(
        @NotNull Long id,
        @NotNull Long iid,
        @Nullable @Size(max = 512) String title,
        @Nullable String description,
        @Nullable GitLabMergeRequestState state,
        @Nullable GitLabMergeRequestAction action,
        @NotBlank @Size(max = 1024) String sourceBranch,
        @NotBlank @Size(max = 1024) String targetBranch,
        @Nullable Long sourceProjectId,
        @Nullable Long targetProjectId,
        @Nullable GitLabEventCommit lastCommit,
        @Nullable @Size(max = 64) String mergeCommitSha,
        @Nullable Boolean workInProgress,
        @Nullable Boolean draft,
        @Nullable @Size(max = 2048) String url,
        @Nullable @JsonDeserialize(using = InstantLooseDeserializer.class) Instant createdAt,
        @Nullable @JsonDeserialize(using = InstantLooseDeserializer.class) Instant updatedAt,
        @Nullable @JsonDeserialize(using = InstantLooseDeserializer.class) Instant mergedAt
) {

    public @Nullable GitEventKind toEventKind() {
        var fromAction = action == null ? null : action.toEventKind();
        if (fromAction != null) {
            return fromAction;
        }
        return state == GitLabMergeRequestState.MERGED ? GitEventKind.MERGE_REQUEST_MERGED : null;
    }

    public @Nullable MergeRequestState toMergeRequestState() {
        return state == null ? null : state.toMergeRequestState();
    }

    public boolean isDraft() {
        return Boolean.TRUE.equals(workInProgress) || Boolean.TRUE.equals(draft);
    }
}
