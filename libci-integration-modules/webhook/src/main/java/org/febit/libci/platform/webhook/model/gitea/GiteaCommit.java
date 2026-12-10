/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.webhook.model.gitea;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.febit.boot.validation.EachSize;
import org.febit.boot.validation.OversizeWarning;
import org.febit.lang.jackson.deser.InstantLooseDeserializer;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonDeserialize;
import tools.jackson.databind.annotation.JsonNaming;

import org.febit.libci.platform.common.domain.git.event.Commit;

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
public record GiteaCommit(
        @NotNull @Size(max = 64) String id,
        @NotNull @OversizeWarning(warn = 4096, error = 16_384) String message,
        @NotNull @Size(max = 2048) String url,
        @Valid @Nullable GiteaCommitUser author,
        @Valid @Nullable GiteaCommitUser committer,
        @Nullable @EachSize(max = 1024) List<String> added,
        @Nullable @EachSize(max = 1024) List<String> removed,
        @Nullable @EachSize(max = 1024) List<String> modified,
        @NotNull
        @JsonDeserialize(using = InstantLooseDeserializer.class)
        Instant timestamp
) {

    public Commit toCommit() {
        return Commit.builder()
                .id(id)
                .message(message)
                .url(url)
                .author(author == null ? null : author.toCommitAuthor())
                .committer(committer == null ? null : committer.toCommitAuthor())
                .timestamp(timestamp)
                .added(added)
                .removed(removed)
                .modified(modified)
                .build();
    }
}
