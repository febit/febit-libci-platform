/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitea.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;

import org.febit.libci.platform.common.security.SecretString;

import lombok.extern.jackson.Jacksonized;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Map;

@Jacksonized
@lombok.Builder(
        builderClassName = "Builder",
        toBuilder = true
)
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonIgnoreProperties(ignoreUnknown = true)
public record GiteaHookEditForm(
        @Nullable Boolean active,
        @Nullable SecretString authorizationHeader,
        @Nullable String branchFilter,
        @Nullable String name,
        @Nullable Map<String, String> config,
        @Nullable List<String> events
) {

    @lombok.Builder(builderClassName = "Builder", toBuilder = true)
    public GiteaHookEditForm {
    }
}
