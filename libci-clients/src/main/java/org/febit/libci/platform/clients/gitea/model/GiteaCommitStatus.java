/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitea.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import org.jspecify.annotations.Nullable;

@JsonIgnoreProperties(ignoreUnknown = true)
public record GiteaCommitStatus(
        @Nullable Long id,
        @Nullable String context,
        @Nullable String description,
        @Nullable GiteaCommitStatusState status,
        @Nullable String targetUrl,
        @Nullable String url,
        @Nullable String createdAt,
        @Nullable String updatedAt,
        @Nullable GiteaUser creator
) {
}
