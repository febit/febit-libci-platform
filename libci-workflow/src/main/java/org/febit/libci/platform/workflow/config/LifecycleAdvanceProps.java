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
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.Duration;

@Validated
@ConfigurationProperties(prefix = "app.lifecycle.advance", ignoreUnknownFields = false)
public record LifecycleAdvanceProps(
        @Valid
        @NotNull
        Retry retry,

        @Valid
        @NotNull
        Debounce debounce,

        @Valid
        @NotNull
        DelayQueue delayQueue
) {

    public record Retry(
            @NotNull
            @Min(0)
            Integer max,

            @NotNull
            Duration delayBase
    ) {
    }

    public record DelayQueue(
            @NotBlank
            String job
    ) {
    }

    public record Debounce(
            @NotNull
            Duration window,

            @NotNull
            Duration max,

            @NotNull
            @Min(1)
            Integer initCap
    ) {
    }
}
