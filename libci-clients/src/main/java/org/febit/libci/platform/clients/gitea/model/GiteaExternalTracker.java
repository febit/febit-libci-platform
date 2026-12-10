/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitea.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import org.jspecify.annotations.Nullable;

@JsonIgnoreProperties(ignoreUnknown = true)
public record GiteaExternalTracker(
        @Nullable String externalTrackerFormat,
        @Nullable String externalTrackerRegexpPattern,
        @Nullable String externalTrackerStyle,
        @Nullable String externalTrackerUrl
) {
}
