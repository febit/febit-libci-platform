/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitea.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import org.febit.libci.platform.common.security.SecretString;

import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Map;

@JsonIgnoreProperties(ignoreUnknown = true)
public record GiteaHook(
        @Nullable Long id,
        @Nullable String type,
        @Nullable String name,
        @Nullable Boolean active,
        @Nullable List<String> events,
        @Nullable Map<String, String> config,
        @Nullable SecretString authorizationHeader,
        @Nullable String branchFilter,
        @Nullable String createdAt,
        @Nullable String updatedAt
) {
}
