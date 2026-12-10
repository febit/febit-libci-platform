/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitlab.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;

import lombok.extern.jackson.Jacksonized;
import org.jspecify.annotations.Nullable;

import java.util.List;

@Jacksonized
@lombok.Builder(
        builderClassName = "Builder",
        toBuilder = true
)
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonIgnoreProperties(ignoreUnknown = true)
public record GitLabProjectAccessTokenCreateForm(
        @lombok.NonNull String name,
        @lombok.NonNull List<String> scopes,
        @lombok.NonNull GitLabAccessLevel accessLevel,
        @Nullable String expiresAt
) {
}
