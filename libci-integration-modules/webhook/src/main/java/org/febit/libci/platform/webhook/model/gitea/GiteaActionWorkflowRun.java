/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.webhook.model.gitea;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.febit.lang.jackson.deser.InstantLooseDeserializer;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonDeserialize;
import tools.jackson.databind.annotation.JsonNaming;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.extern.jackson.Jacksonized;
import org.jspecify.annotations.Nullable;

import java.time.Instant;

@JsonIgnoreProperties(ignoreUnknown = true)
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
@Jacksonized
@lombok.Builder(
        builderClassName = "Builder"
)
public record GiteaActionWorkflowRun(
        @NotNull Long id,
        @NotNull @Size(max = 2048) String url,
        @Nullable @Size(max = 2048) String previousAttemptUrl,
        @NotNull @Size(max = 2048) String htmlUrl,
        @NotNull @Size(max = 2048) String jobsUrl,
        @NotNull @Size(max = 2048) String logsUrl,
        @NotNull @Size(max = 2048) String artifactsUrl,
        @NotNull @Size(max = 2048) String cancelUrl,
        @NotNull @Size(max = 2048) String rerunUrl,
        @NotNull @Size(max = 255) String displayTitle,
        @NotNull @Size(max = 1024) String path,
        @NotNull @Size(max = 128) String event,
        @NotNull Long runAttempt,
        @NotNull Long runNumber,
        @Nullable Long repositoryId,
        @NotNull @Size(max = 64) String headSha,
        @Nullable @Size(max = 1024) String headBranch,
        @NotNull @Size(max = 128) String status,
        @Valid @Nullable GiteaUser actor,
        @Valid @Nullable GiteaUser triggerActor,
        @Valid @Nullable GiteaRepository repository,
        @Valid @Nullable GiteaRepository headRepository,
        @Nullable @Size(max = 128) String conclusion,
        @NotNull
        @JsonDeserialize(using = InstantLooseDeserializer.class)
        Instant createdAt,
        @NotNull
        @JsonDeserialize(using = InstantLooseDeserializer.class)
        Instant updatedAt,
        @NotNull
        @JsonDeserialize(using = InstantLooseDeserializer.class)
        Instant startedAt,
        @NotNull
        @JsonDeserialize(using = InstantLooseDeserializer.class)
        Instant completedAt
) {
}
