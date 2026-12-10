/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import org.febit.libci.platform.common.security.SecretString;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import org.jspecify.annotations.Nullable;

import java.net.URI;
import java.util.List;

@Validated
@ConfigurationProperties(prefix = "app.etcd", ignoreUnknownFields = false)
public record EtcdProps(
        @NotEmpty
        List<URI> endpoints,

        @Nullable
        String user,

        @Nullable
        SecretString password,

        @NotBlank
        String namespace,

        @NotNull
        @Positive
        Long connectTimeoutMillis,

        @NotNull
        @Positive
        Long keepaliveTimeoutMillis,

        @NotNull
        @Positive
        Long readTimeoutMillis,

        @NotNull
        @Positive
        Long writeTimeoutMillis
) {
}
