/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitea.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import org.jspecify.annotations.Nullable;

@JsonIgnoreProperties(ignoreUnknown = true)
public record GiteaPullRequestEndpoint(
        @Nullable String label,
        @Nullable String ref,
        @Nullable String sha,
        @Nullable Long repoId,
        @Nullable GiteaRepository repository
) {
}
