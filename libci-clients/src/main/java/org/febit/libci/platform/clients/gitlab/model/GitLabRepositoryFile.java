/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitlab.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import org.jspecify.annotations.Nullable;

@JsonIgnoreProperties(ignoreUnknown = true)
public record GitLabRepositoryFile(
        @Nullable String fileName,
        @Nullable String filePath,
        @Nullable String content,
        @Nullable String encoding,
        @Nullable String ref,
        @Nullable String blobId,
        @Nullable String commitId,
        @Nullable String lastCommitId,
        @Nullable String contentSha256,
        @Nullable Integer size
) {
}
