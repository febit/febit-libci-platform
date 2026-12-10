/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.config.guard;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.NotNull;

import java.time.Duration;

@Validated
@ConfigurationProperties(prefix = "app.guard.reconcile", ignoreUnknownFields = false)
public record GuardReconcileProps(
        @NotNull
        Duration createdMaxAge,

        @NotNull
        Duration retryResettingMaxAge
) {
}
