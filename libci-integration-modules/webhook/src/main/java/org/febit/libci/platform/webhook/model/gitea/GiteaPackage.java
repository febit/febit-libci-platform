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
public record GiteaPackage(
        @NotNull Long id,
        @Valid @Nullable GiteaUser owner,
        @Valid @Nullable GiteaRepository repository,
        @Valid @Nullable GiteaUser creator,
        @NotNull @Size(max = 64) String type,
        @NotNull @Size(max = 255) String name,
        @NotNull @Size(max = 128) String version,
        @NotNull @Size(max = 2048) String htmlUrl,
        @NotNull
        @JsonDeserialize(using = InstantLooseDeserializer.class)
        Instant createdAt
) {
}
