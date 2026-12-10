/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.webhook.model.gitlab;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.febit.boot.validation.EachSize;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.extern.jackson.Jacksonized;
import org.jspecify.annotations.Nullable;

import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
@Jacksonized
@lombok.Builder(builderClassName = "Builder")
public record GitLabPushEvent(
        @NotBlank @Size(max = 64) String objectKind,
        @Nullable @Size(max = 64) String eventName,
        @Nullable @Size(max = 64) String before,
        @Nullable @Size(max = 64) String after,
        @NotBlank @Size(max = 1024) String ref,
        @Nullable Boolean refProtected,
        @Nullable @Size(max = 64) String checkoutSha,
        @Nullable Long userId,
        @Nullable @Size(max = 255) String userName,
        @Nullable @Size(max = 255) String userUsername,
        @Nullable @Size(max = 256) String userEmail,
        @Nullable @Size(max = 2048) String userAvatar,
        @Nullable Long projectId,
        @Valid @NotNull GitLabEventProject project,
        @Valid @NotNull GitLabEventRepository repository,
        @Nullable @EachSize(max = 1024) List<@Valid @NotNull GitLabEventCommit> commits,
        @Nullable Integer totalCommitsCount
) implements GitLabEvent {

    private static final String OBJECT_KIND_PUSH = "push";
    private static final int EMPTY_ID = 0;

    @Override
    public String objectKind() {
        return objectKind;
    }

    @Override
    public GitLabEventKind eventKind() {
        return OBJECT_KIND_PUSH.equals(objectKind) ? GitLabEventKind.PUSH : GitLabEventKind.TAG_PUSH;
    }

    @Override
    public GitLabEventProject project() {
        return project;
    }

    @Override
    public GitLabEventUser sender() {
        return new GitLabEventUser(userId == null ? EMPTY_ID : userId, userName, userUsername, userEmail, userAvatar);
    }
}
