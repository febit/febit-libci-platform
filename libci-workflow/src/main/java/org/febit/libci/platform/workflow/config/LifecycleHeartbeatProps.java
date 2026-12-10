/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.time.Duration;

@Validated
@ConfigurationProperties(prefix = "app.lifecycle.heartbeat", ignoreUnknownFields = false)
public record LifecycleHeartbeatProps(
        @Valid
        @NotNull
        Runner runner,

        @Valid
        @NotNull
        Job job
) {

    public record Runner(
            @NotNull
            Duration ttl,

            @NotNull
            @Min(1)
            Integer maxSize
    ) {
    }

    public record Job(
            @NotNull
            Duration ttl,

            @NotNull
            @Min(1)
            Integer maxSize
    ) {
    }
}
