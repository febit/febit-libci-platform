/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.webhook.model.gitea;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.febit.boot.validation.OversizeWarning;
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
@lombok.Builder(
        builderClassName = "Builder"
)
public record GiteaRepoCreateEvent(
        @Valid @NotNull GiteaRepository repository,
        @Valid @NotNull GiteaUser sender,
        @NotBlank @Size(max = 64) String sha,
        @NotBlank @Size(max = 1024) String ref,
        @NotBlank @Size(max = 128) String refType,
        @Nullable @Size(max = 1024) String masterBranch,
        @Nullable @OversizeWarning(warn = 4096, error = 16_384) String description
) implements GiteaEvent {

    @Override
    public GiteaEventKind eventKind() {
        return GiteaEventKind.CREATE;
    }

    public boolean isTagRef() {
        return GiteaRefTypes.isTag(refType);
    }
}
