/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitea.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import org.jspecify.annotations.Nullable;

@JsonIgnoreProperties(ignoreUnknown = true)
public record GiteaContent(
        @Nullable String name,
        @Nullable String path,
        @Nullable String sha,
        @Nullable GiteaContentType type,
        @Nullable String encoding,
        @Nullable String content,
        @Nullable Long size,
        @Nullable String downloadUrl,
        @Nullable String htmlUrl,
        @Nullable String target,
        @Nullable String mode,
        @Nullable String lastCommitSha,
        @Nullable String lastCommitMessage,
        @Nullable String lastAuthorDate,
        @Nullable String lastCommitterDate
) {
}
