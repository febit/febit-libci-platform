/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.webhook.model.gitea;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import org.febit.boot.validation.OversizeWarning;
import org.febit.lang.jackson.deser.InstantLooseDeserializer;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonDeserialize;
import tools.jackson.databind.annotation.JsonNaming;

import org.febit.libci.platform.common.domain.git.event.RepoVisibility;
import org.febit.libci.platform.common.domain.git.event.Repository;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.extern.jackson.Jacksonized;

import java.time.Instant;

@JsonIgnoreProperties(ignoreUnknown = true)
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
@Jacksonized
@lombok.Builder(
        builderClassName = "Builder"
)
public record GiteaRepository(
        @NotNull Long id,
        @NotNull @Size(max = 128) String name,
        @NotNull @Size(max = 255) String fullName,
        @JsonProperty("private")
        @NotNull
        Boolean private_,
        @Valid @NotNull GiteaUser owner,
        @NotNull @Size(max = 2048) String htmlUrl,
        @NotNull @Size(max = 2048) String cloneUrl,
        @NotNull @Size(max = 2048) String sshUrl,
        @NotNull @Size(max = 1024) String defaultBranch,
        @NotNull @OversizeWarning(warn = 4096, error = 16_384) String description,
        @NotNull
        @JsonDeserialize(using = InstantLooseDeserializer.class)
        Instant createdAt,
        @NotNull
        @JsonDeserialize(using = InstantLooseDeserializer.class)
        Instant updatedAt
) {

    /**
     * The event copy of this repository.
     *
     * <p>{@code platformRepoId} is the platform's own repo id: the native payload id never reaches an event, so it is
     * not read here.
     */
    public Repository toRepository(Long platformRepoId) {
        return Repository.builder()
                .id(platformRepoId)
                .name(name)
                .fullPath(fullName)
                .url(htmlUrl)
                .defaultBranch(defaultBranch)
                .visibility(private_ ? RepoVisibility.PRIVATE : RepoVisibility.PUBLIC)
                .description(description)
                .build();
    }
}
