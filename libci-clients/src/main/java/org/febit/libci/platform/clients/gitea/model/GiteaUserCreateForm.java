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
public record GiteaUserCreateForm(
        String username,
        String email,
        @Nullable String fullName,
        @Nullable String loginName,
        @Nullable SecretString password,
        @Nullable Boolean mustChangePassword,
        @Nullable Boolean restricted,
        @Nullable Boolean sendNotify,
        @Nullable Long sourceId,
        @Nullable String visibility,
        @Nullable String createdAt
) {
    @lombok.Builder(builderClassName = "Builder", toBuilder = true)
    public GiteaUserCreateForm {
    }
}
