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
public record GiteaIssue(
        @NotNull Long id,
        @NotNull @Size(max = 2048) String url,
        @NotNull @Size(max = 2048) String htmlUrl,
        @NotNull Long number,
        @Valid @Nullable GiteaUser user,
        @NotNull @Size(max = 255) String title,
        @NotNull @OversizeWarning(warn = 4096, error = 16_384) String body,
        @NotNull @Size(max = 1024) String ref,
        @NotNull @Size(max = 128) String state,
        @NotNull Boolean isLocked,
        @NotNull Long comments,
        @NotNull
        @JsonDeserialize(using = InstantLooseDeserializer.class)
        Instant createdAt,
        @NotNull
        @JsonDeserialize(using = InstantLooseDeserializer.class)
        Instant updatedAt,
        @NotNull
        @JsonDeserialize(using = InstantLooseDeserializer.class)
        Instant closedAt
) {
}
