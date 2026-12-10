/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitea.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import org.jspecify.annotations.Nullable;

import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record GiteaCombinedStatus(
        @Nullable String sha,
        @Nullable GiteaCommitStatusState state,
        @Nullable Long totalCount,
        @Nullable List<GiteaCommitStatus> statuses,
        @Nullable String commitUrl,
        @Nullable String url,
        @Nullable GiteaRepository repository
) {
}
