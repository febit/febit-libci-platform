/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitea.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.febit.lang.jackson.deser.InstantLooseDeserializer;
import tools.jackson.databind.annotation.JsonDeserialize;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record GiteaCommit(
        @NonNull String sha,
        @NonNull String url,
        @NonNull String htmlUrl,
        @JsonDeserialize(using = InstantLooseDeserializer.class)
        @NonNull Instant created,
        @NonNull GiteaUser author,
        @NonNull GiteaUser committer,
        @NonNull Detail commit,
        @Nullable List<File> files,
        @Nullable List<GiteaCommitMeta> parents,
        @Nullable Stats stats
) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Detail(
            @NonNull CommitUser author,
            @NonNull CommitUser committer,
            @NonNull String message,
            @Nullable GiteaCommitMeta tree,
            @Nullable String url,
            @Nullable GiteaVerification verification
    ) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record CommitUser(
            @JsonDeserialize(using = InstantLooseDeserializer.class)
            @NonNull Instant date,
            @NonNull String email,
            @NonNull String name
    ) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record File(
            @Nullable String filename,
            @Nullable String status
    ) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Stats(
            @Nullable Long additions,
            @Nullable Long deletions,
            @Nullable Long total
    ) {
    }
}
