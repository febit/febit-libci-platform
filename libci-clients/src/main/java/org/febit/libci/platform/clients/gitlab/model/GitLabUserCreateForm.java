/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitlab.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;

import org.febit.libci.platform.common.security.SecretString;

import lombok.extern.jackson.Jacksonized;
import org.jspecify.annotations.Nullable;

@Jacksonized
@lombok.Builder(
        builderClassName = "Builder",
        toBuilder = true
)
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonIgnoreProperties(ignoreUnknown = true)
public record GitLabUserCreateForm(
        @lombok.NonNull String username,
        @lombok.NonNull String name,
        @lombok.NonNull String email,
        @Nullable SecretString password,
        @Nullable Boolean admin,
        @Nullable Boolean skipConfirmation,
        @Nullable Boolean forceRandomPassword,
        @Nullable Boolean resetPassword,
        @Nullable Integer projectsLimit
) {
}
