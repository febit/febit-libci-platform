/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.webhook.model.gitlab;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.extern.jackson.Jacksonized;
import org.jspecify.annotations.Nullable;

@JsonIgnoreProperties(ignoreUnknown = true)
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
@Jacksonized
@lombok.Builder(builderClassName = "Builder")
public record GitLabNoteEvent(
        @NotBlank @Size(max = 64) String objectKind,
        @Valid @NotNull GitLabEventUser user,
        @Nullable Long projectId,
        @Valid @NotNull GitLabEventProject project,
        @Valid @Nullable GitLabEventRepository repository,
        @Valid @NotNull GitLabNoteAttributes objectAttributes,
        @Valid @Nullable GitLabMergeRequestAttributes mergeRequest,
        @Nullable Object commit,
        @Nullable Object issue,
        @Nullable Object snippet
) implements GitLabEvent {

    @Override
    public String objectKind() {
        return objectKind;
    }

    @Override
    public GitLabEventKind eventKind() {
        return GitLabEventKind.NOTE;
    }

    @Override
    public GitLabEventProject project() {
        return project;
    }

    @Override
    public GitLabEventUser sender() {
        return user;
    }
}
