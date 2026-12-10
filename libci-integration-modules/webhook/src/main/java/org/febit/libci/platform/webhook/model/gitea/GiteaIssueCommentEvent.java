/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.webhook.model.gitea;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.extern.jackson.Jacksonized;
import org.jspecify.annotations.Nullable;

@JsonIgnoreProperties(ignoreUnknown = true)
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
@Jacksonized
@lombok.Builder(
        builderClassName = "Builder"
)
public record GiteaIssueCommentEvent(
        @NotNull GiteaIssueCommentAction action,
        @Valid @NotNull GiteaIssue issue,
        @Valid @Nullable GiteaPullRequest pullRequest,
        @Valid @NotNull GiteaComment comment,
        @Valid @Nullable GiteaChanges changes,
        @Valid @NotNull GiteaRepository repository,
        @Valid @NotNull GiteaUser sender,
        @NotNull Boolean isPull
) implements GiteaEvent {

    @Override
    public GiteaEventKind eventKind() {
        return GiteaEventKind.ISSUE_COMMENT;
    }
}
