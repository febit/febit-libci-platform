/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.boot.config.auth;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

@Validated
@ConfigurationProperties(prefix = "app.runner.tokens", ignoreUnknownFields = false)
public record RunnerTokensProps(
        @NotNull
        @Positive
        Integer runnerExpireSeconds,

        @NotNull
        @Positive
        Integer jobExpireSeconds,

        @NotNull
        @Positive
        Integer jobMaxExpireSeconds
) {

    public RunnerTokensProps {
        if (jobExpireSeconds != null && jobMaxExpireSeconds != null
                && jobMaxExpireSeconds < jobExpireSeconds) {
            throw new IllegalArgumentException(
                    "app.runner.tokens.job-max-expire-seconds (" + jobMaxExpireSeconds
                            + ") must not be below job-expire-seconds (" + jobExpireSeconds + ')');
        }
    }
}
