/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import org.jspecify.annotations.Nullable;

@Validated
@ConfigurationProperties(prefix = "app.internal.tokens", ignoreUnknownFields = false)
public record InternalTokensProps(
        @NotNull
        @Min(60)
        Integer expireSeconds,

        // Absent means "reuse expireSeconds".
        @Nullable
        @Min(60)
        Integer webhookExpireSeconds
) {
}
