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
public record GitLabTag(
        @Nullable String name,
        @Nullable String message,
        @Nullable GitLabCommit commit,
        @Nullable Release release,
        @JsonDeserialize(using = InstantLooseDeserializer.class)
        @Nullable Instant createdAt
) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Release(
            @Nullable String tagName,
            @Nullable String description,
            @JsonDeserialize(using = InstantLooseDeserializer.class)
            @Nullable Instant createdAt
    ) {
    }
}
