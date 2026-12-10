/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.webhook.model.gitlab;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.febit.boot.validation.OversizeWarning;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

import org.febit.libci.platform.common.domain.git.event.Repository;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.extern.jackson.Jacksonized;
import org.jspecify.annotations.Nullable;

@JsonIgnoreProperties(ignoreUnknown = true)
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
@Jacksonized
@lombok.Builder(builderClassName = "Builder")
public record GitLabEventProject(
        @NotNull Long id,
        @Nullable @Size(max = 255) String name,
        @NotBlank @Size(max = 512) String pathWithNamespace,
        @Nullable @Size(max = 2048) String webUrl,
        @Nullable @Size(max = 128) String defaultBranch,
        @Nullable Integer visibilityLevel,
        @Nullable @OversizeWarning(warn = 4096, error = 16_384) String description
) {

    public Repository toRepository(Long platformRepoId) {
        return Repository.builder()
                .id(platformRepoId)
                .name(name)
                .fullPath(pathWithNamespace)
                .url(webUrl)
                .defaultBranch(defaultBranch)
                .visibility(GitLabVisibility.visibilityOf(visibilityLevel))
                .description(description)
                .build();
    }
}
