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
public record GiteaActionWorkflow(
        @Nullable @Size(max = 255) String id,
        @Nullable @Size(max = 255) String name,
        @Nullable @Size(max = 1024) String path,
        @Nullable @Size(max = 128) String state,
        @Nullable
        @JsonDeserialize(using = InstantLooseDeserializer.class)
        Instant createdAt,
        @Nullable
        @JsonDeserialize(using = InstantLooseDeserializer.class)
        Instant updatedAt,
        @Nullable @Size(max = 2048) String url,
        @Nullable @Size(max = 2048) String htmlUrl,
        @Nullable @Size(max = 2048) String badgeUrl,
        @Nullable
        @JsonDeserialize(using = InstantLooseDeserializer.class)
        Instant deletedAt
) {
}
