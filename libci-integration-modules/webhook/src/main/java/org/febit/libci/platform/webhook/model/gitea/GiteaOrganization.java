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
public record GiteaOrganization(
        @NotNull Long id,
        @Nullable @Size(max = 255) String name,
        @Nullable @Size(max = 255) String fullName,
        @Nullable @Size(max = 256) String email,
        @Nullable @Size(max = 2048) String avatarUrl,
        @Nullable @OversizeWarning(warn = 4096, error = 16_384) String description,
        @Nullable @Size(max = 2048) String website,
        @Nullable @OversizeWarning(warn = 4096, error = 16_384) String location,
        @Nullable @Size(max = 128) String visibility,
        @Nullable @Size(max = 255) String username,
        @NotNull Boolean repoAdminChangeTeamAccess
) {
}
