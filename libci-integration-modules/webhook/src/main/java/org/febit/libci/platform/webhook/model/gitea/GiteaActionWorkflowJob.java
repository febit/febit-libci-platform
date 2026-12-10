/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.webhook.model.gitea;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.febit.boot.validation.EachSize;
import org.febit.lang.jackson.deser.InstantLooseDeserializer;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonDeserialize;
import tools.jackson.databind.annotation.JsonNaming;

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
public record GiteaActionWorkflowJob(
        @NotNull Long id,
        @NotNull @Size(max = 2048) String url,
        @NotNull @Size(max = 2048) String htmlUrl,
        @NotNull Long runId,
        @NotNull @Size(max = 2048) String runUrl,
        @NotNull @Size(max = 255) String name,
        @Nullable @EachSize(max = 64) List<String> labels,
        @NotNull Long runAttempt,
        @NotNull @Size(max = 64) String headSha,
        @Nullable @Size(max = 1024) String headBranch,
        @NotNull @Size(max = 128) String status,
        @Nullable @Size(max = 128) String conclusion,
        @Nullable Long runnerId,
        @Nullable @Size(max = 255) String runnerName,
        @Nullable
        @JsonDeserialize(using = InstantLooseDeserializer.class)
        Instant createdAt,
        @Nullable
        @JsonDeserialize(using = InstantLooseDeserializer.class)
        Instant startedAt,
        @Nullable
        @JsonDeserialize(using = InstantLooseDeserializer.class)
        Instant completedAt
) {
}
