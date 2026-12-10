/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import org.febit.libci.platform.common.security.SecretString;
import org.febit.libci.platform.common.validation.PositiveDuration;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.time.Duration;

@Validated
@ConfigurationProperties(prefix = "app.biz.job-fetch", ignoreUnknownFields = false)
public record JobFetchProps(
        @NotNull
        @PositiveDuration
        Duration timeout,

        @NotNull
        @PositiveDuration
        Duration pollTimeout,

        @NotNull
        @Positive
        Integer candidateFetchLimit,

        @NotNull
        @PositiveDuration
        Duration cooldownBase,

        @NotNull
        @PositiveDuration
        Duration cooldownCap,

        @NotNull
        @PositiveDuration
        Duration statsInterval,

        @NotNull
        @PositiveDuration
        Duration statsStuckAfter,

        @NotNull
        @Positive
        Integer statsLimit,

        @NotNull
        @PositiveDuration
        Duration reconcileInterval,

        @Valid
        @NotNull
        H2Props h2
) {

    private static final int MAX_BACKOFF_SHIFT = 16;

    public JobFetchProps {
        if (cooldownBase != null && cooldownCap != null && cooldownBase.compareTo(cooldownCap) > 0) {
            throw new IllegalArgumentException(
                    "app.biz.job-fetch.cooldown-base (" + cooldownBase
                            + ") must not exceed cooldown-cap (" + cooldownCap + ')');
        }
    }

    public Duration backoffOf(int failCount) {
        if (failCount <= 1) {
            return cooldownBase.compareTo(cooldownCap) > 0 ? cooldownCap : cooldownBase;
        }
        // Clamp the shift: a large failCount must not overflow the multiplication.
        var scaled = cooldownBase.multipliedBy(1L << Math.min(failCount - 1, MAX_BACKOFF_SHIFT));
        return scaled.compareTo(cooldownCap) > 0 ? cooldownCap : scaled;
    }

    /**
     * Never register this H2 as the Spring DataSource: it would shadow PostgreSQL.
     */
    public record H2Props(
            @NotBlank
            String url,

            @NotBlank
            String username,

            @NotNull
            SecretString password,

            @NotNull
            @Positive
            Integer maxConnections
    ) {
    }
}
