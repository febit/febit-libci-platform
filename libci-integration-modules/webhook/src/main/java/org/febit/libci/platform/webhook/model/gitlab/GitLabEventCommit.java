/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.webhook.model.gitlab;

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
@lombok.Builder(builderClassName = "Builder")
public record GitLabEventCommit(
        @NotNull @Size(max = 64) String id,
        @Nullable @OversizeWarning(warn = 4096, error = 16_384) String message,
        @Nullable @Size(max = 512) String title,
        @Nullable @Size(max = 2048) String url,
        @Valid @Nullable GitLabCommitAuthor author,
        @Nullable @JsonDeserialize(using = InstantLooseDeserializer.class) Instant timestamp,
        @Nullable @EachSize(max = 1024) List<String> added,
        @Nullable @EachSize(max = 1024) List<String> modified,
        @Nullable @EachSize(max = 1024) List<String> removed
) {

    public Commit toCommit() {
        return new Commit(
                id, message, url,
                author == null ? null : author.toCommitAuthor(), null, timestamp,
                added, removed, modified
        );
    }
}
