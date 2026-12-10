/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitea.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import lombok.extern.jackson.Jacksonized;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

@Jacksonized
@lombok.Builder(
        builderClassName = "Builder",
        toBuilder = true
)
@JsonIgnoreProperties(ignoreUnknown = true)
public record GiteaStatusCreateForm(
        @NonNull GiteaCommitStatusState state,
        @Nullable String targetUrl,
        @Nullable String description,
        @Nullable String context
) {

}
