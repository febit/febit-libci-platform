/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitlab.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;

import lombok.extern.jackson.Jacksonized;
import org.jspecify.annotations.Nullable;

@Jacksonized
@lombok.Builder(
        builderClassName = "Builder",
        toBuilder = true
)
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonIgnoreProperties(ignoreUnknown = true)
public record GitLabStatusCreateForm(
        @lombok.NonNull GitLabCommitStatusState state,
        @Nullable String name,
        @Nullable String targetUrl,
        @Nullable String description,
        @Nullable String ref,
        @Nullable Long pipelineId,
        @Nullable Double coverage
) {
}
