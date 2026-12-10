/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.unit.DataSize;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.jspecify.annotations.Nullable;

@Validated
@ConfigurationProperties(prefix = "app.biz.jobs-trace", ignoreUnknownFields = false)
public record JobTraceProps(
        @NotBlank
        String storeDir,

        @Nullable
        Integer updateIntervalSeconds,

        // The offset comes from the Runner, so it needs a hard cap or one malicious stream fills the disk.
        @NotNull
        DataSize maxBytes
) {
}
