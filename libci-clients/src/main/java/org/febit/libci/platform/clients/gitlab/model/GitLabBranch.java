/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitlab.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import org.jspecify.annotations.Nullable;

@JsonIgnoreProperties(ignoreUnknown = true)
public record GitLabBranch(
        @Nullable String name,
        @JsonProperty("protected")
        @Nullable Boolean protected_,
        @JsonProperty("default")
        @Nullable Boolean default_,
        @Nullable Boolean canPush,
        @Nullable Boolean developersCanMerge,
        @Nullable Boolean developersCanPush,
        @Nullable Boolean merged,
        @Nullable GitLabCommit commit
) {
}
