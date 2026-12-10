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
public record GiteaRelease(
        @NotNull Long id,
        @NotNull @Size(max = 255) String tagName,
        @NotNull @Size(max = 1024) String targetCommitish,
        @NotNull @Size(max = 255) String name,
        @NotNull @OversizeWarning(warn = 4096, error = 16_384) String body,
        @NotNull @Size(max = 2048) String url,
        @NotNull @Size(max = 2048) String htmlUrl,
        @NotNull @Size(max = 2048) String tarballUrl,
        @NotNull @Size(max = 2048) String zipballUrl,
        @NotNull @Size(max = 2048) String uploadUrl,
        @NotNull Boolean draft,
        @NotNull Boolean prerelease,
        @NotNull
        @JsonDeserialize(using = InstantLooseDeserializer.class)
        Instant createdAt,
        @NotNull
        @JsonDeserialize(using = InstantLooseDeserializer.class)
        Instant publishedAt,
        @Valid @Nullable GiteaUser author
) {
}
