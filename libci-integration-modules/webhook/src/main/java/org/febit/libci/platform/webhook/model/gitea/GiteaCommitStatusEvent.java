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

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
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
public record GiteaCommitStatusEvent(
        @Valid @NotNull GiteaCommit commit,
        @NotBlank @Size(max = 255) String context,
        @Nullable
        @JsonDeserialize(using = InstantLooseDeserializer.class)
        Instant createdAt,
        @Nullable @OversizeWarning(warn = 4096, error = 16_384) String description,
        @NotNull Long id,
        @Valid @NotNull GiteaRepository repository,
        @Valid @NotNull GiteaUser sender,
        @NotBlank @Size(max = 64) String sha,
        @NotBlank @Size(max = 128) String state,
        @Nullable @Size(max = 2048) String targetUrl,
        @Nullable
        @JsonDeserialize(using = InstantLooseDeserializer.class)
        Instant updatedAt
) implements GiteaEvent {

    @Override
    public GiteaEventKind eventKind() {
        return GiteaEventKind.STATUS;
    }
}
