/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitea.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import org.jspecify.annotations.NonNull;

@JsonIgnoreProperties(ignoreUnknown = true)
public record GiteaTag(
        @NonNull String name,
        @NonNull String id,
        String message,
        @NonNull GiteaCommitMeta commit,
        String tarballUrl,
        String zipballUrl
) {
}
