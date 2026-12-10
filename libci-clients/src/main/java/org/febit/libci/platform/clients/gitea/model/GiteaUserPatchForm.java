/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitea.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;

import org.febit.libci.platform.common.security.SecretString;

import org.jspecify.annotations.Nullable;

@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonIgnoreProperties(ignoreUnknown = true)
public record GiteaUserPatchForm(
        @Nullable String loginName,
        @Nullable String fullName,
        @Nullable String email,
        @Nullable SecretString password,
        @Nullable Boolean active,
        @Nullable Boolean admin,
        @Nullable Boolean restricted,
        @Nullable Boolean prohibitLogin,
        @Nullable Boolean allowGitHook,
        @Nullable Boolean mustChangePassword,
        @lombok.NonNull Long sourceId,
        @Nullable String visibility,
        @Nullable Long maxRepoCreation,
        @Nullable String description,
        @Nullable String location,
        @Nullable String website
) {
    @lombok.Builder(builderClassName = "Builder", toBuilder = true)
    public GiteaUserPatchForm {
    }
}
