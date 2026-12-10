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
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.extern.jackson.Jacksonized;

@JsonIgnoreProperties(ignoreUnknown = true)
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
@Jacksonized
@lombok.Builder(
        builderClassName = "Builder"
)
public record GiteaRepoDeleteEvent(
        @Valid @NotNull GiteaRepository repository,
        @Valid @NotNull GiteaUser sender,
        @NotBlank @Size(max = 1024) String ref,
        @NotBlank @Size(max = 128) String refType,
        @NotBlank @Size(max = 128) String pusherType
) implements GiteaEvent {

    @Override
    public GiteaEventKind eventKind() {
        return GiteaEventKind.DELETE;
    }

    public boolean isTagRef() {
        return GiteaRefTypes.isTag(refType);
    }

    public boolean isBranchRef() {
        return GiteaRefTypes.isBranch(refType);
    }
}
