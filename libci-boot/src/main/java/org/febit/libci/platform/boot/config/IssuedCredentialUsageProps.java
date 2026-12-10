/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.boot.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.time.Duration;

@Validated
@ConfigurationProperties(prefix = "app.issued-credential.usage", ignoreUnknownFields = false)
public record IssuedCredentialUsageProps(
        @NotNull
        @Positive
        Integer maxTracked,

        @NotNull
        Duration flushInterval
) {
}
