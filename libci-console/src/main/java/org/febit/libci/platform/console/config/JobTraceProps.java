/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

@Validated
@ConfigurationProperties(prefix = "app.biz.jobs-trace", ignoreUnknownFields = false)
public record JobTraceProps(
        @NotBlank
        String storeDir,

        // Slicing is time-driven; lowering this interval catches up faster but never enlarges a single event.
        @NotNull
        @Positive
        Long sliceIntervalMillis
) {
}
