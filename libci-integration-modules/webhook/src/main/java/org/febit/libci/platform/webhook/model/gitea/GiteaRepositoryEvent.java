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
public record GiteaRepositoryEvent(
        @NotNull GiteaRepoAction action,
        @Valid @NotNull GiteaRepository repository,
        @Valid @Nullable GiteaOrganization organization,
        @Valid @NotNull GiteaUser sender,
        @Valid @Nullable GiteaChanges changes
) implements GiteaEvent {

    @Override
    public GiteaEventKind eventKind() {
        return GiteaEventKind.REPOSITORY;
    }
}
