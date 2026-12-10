/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

@Validated
@ConfigurationProperties(prefix = "app.user.login", ignoreUnknownFields = false)
public record UserLoginProps(
        @NotNull
        @Positive
        Integer tokenExpireSeconds,

        @NotNull
        @Min(60)
        @Max(900)
        Integer mfaChallengeExpireSeconds,

        @NotBlank
        String mfaIssuer
) {
}
