/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitlab.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.febit.lang.jackson.deser.InstantLooseDeserializer;
import tools.jackson.databind.annotation.JsonDeserialize;

import org.jspecify.annotations.Nullable;

import java.time.Instant;

@JsonIgnoreProperties(ignoreUnknown = true)
public record GitLabCommitStatus(
        @Nullable Long id,
        @Nullable String sha,
        @Nullable String ref,
        @Nullable GitLabCommitStatusState status,
        @Nullable String name,
        @Nullable String targetUrl,
        @Nullable String description,
        @Nullable Double coverage,
        @Nullable Long pipelineId,
        @Nullable Boolean allowFailure,
        @JsonDeserialize(using = InstantLooseDeserializer.class)
        @Nullable Instant createdAt,
        @JsonDeserialize(using = InstantLooseDeserializer.class)
        @Nullable Instant startedAt,
        @JsonDeserialize(using = InstantLooseDeserializer.class)
        @Nullable Instant finishedAt,
        @Nullable GitLabUser author
) {
}
