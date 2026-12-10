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

@Validated
@ConfigurationProperties(prefix = "app.integration.webhook.trigger.consumer", ignoreUnknownFields = false)
public record WebhookConsumerProps(
        @NotNull
        @Min(1)
        Integer concurrency,

        @NotNull
        @Min(1)
        Integer prefetch,

        @NotNull
        Boolean missingQueuesFatal
) {
}
