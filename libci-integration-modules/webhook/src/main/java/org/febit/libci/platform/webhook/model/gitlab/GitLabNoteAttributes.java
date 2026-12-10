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

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.extern.jackson.Jacksonized;
import org.jspecify.annotations.Nullable;

import java.time.Instant;

@JsonIgnoreProperties(ignoreUnknown = true)
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
@Jacksonized
@lombok.Builder(builderClassName = "Builder")
public record GitLabNoteAttributes(
        @NotNull Long id,
        @Nullable @Size(max = 16_384) String note,
        @Nullable GitLabNoteableType noteableType,
        @Nullable Long noteableId,
        @Nullable Long authorId,
        @Nullable @JsonDeserialize(using = InstantLooseDeserializer.class) Instant createdAt,
        @Nullable @JsonDeserialize(using = InstantLooseDeserializer.class) Instant updatedAt,
        @Nullable Long projectId,
        @Nullable @Size(max = 64) String commitId,
        @Nullable Boolean system
) {

    private static final String RETEST_COMMAND = "/retest";

    public boolean isRetestOnMergeRequest() {
        if (!Boolean.FALSE.equals(system)) {
            return false;
        }
        if (noteableType != GitLabNoteableType.MERGE_REQUEST) {
            return false;
        }
        return note != null && RETEST_COMMAND.equals(note.trim());
    }
}
