/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.config.guard;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.time.Duration;

@Validated
@ConfigurationProperties(prefix = "app.guard.cleanup", ignoreUnknownFields = false)
public record GuardCleanupProps(
        @NotNull
        @Min(1)
        Integer pageSize,

        @NotNull
        @Min(1)
        Integer workers,

        @NotNull
        @Min(1)
        Integer queueCapacity,

        @NotNull
        Duration interval,

        @NotNull
        Duration tryLockTimeout
) {
}
