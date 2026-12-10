/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.webhook.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.time.Duration;

@Validated
@ConfigurationProperties(prefix = "app.integration.webhook.trigger.retry", ignoreUnknownFields = false)
public record WebhookRetryProps(
        @NotNull
        @Min(0)
        Integer maxRetries,

        @NotNull
        Duration backoff
) {
}
