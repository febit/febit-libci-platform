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
public record GiteaComment(
        @NotNull Long id,
        @Nullable @Size(max = 2048) String htmlUrl,
        @Nullable @OversizeWarning(warn = 4096, error = 16_384) String body,
        @Valid @Nullable GiteaUser user,
        @Nullable
        @JsonDeserialize(using = InstantLooseDeserializer.class)
        Instant createdAt,
        @Nullable
        @JsonDeserialize(using = InstantLooseDeserializer.class)
        Instant updatedAt
) {
}
