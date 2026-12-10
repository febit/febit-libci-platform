/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitea.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

import org.jspecify.annotations.Nullable;

@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonIgnoreProperties(ignoreUnknown = true)
public record GiteaUserFilter(
        @Nullable Long sourceId,
        @Nullable String loginName,
        @Nullable String q,
        @Nullable String visibility,
        @Nullable Boolean isActive,
        @Nullable Boolean isAdmin,
        @Nullable Boolean isRestricted,
        @JsonProperty("is_2fa_enabled")
        @Nullable Boolean is2FaEnabled,
        @Nullable Boolean isProhibitLogin
) {
    @lombok.Builder(builderClassName = "Builder", toBuilder = true)
    public GiteaUserFilter {
    }
}
