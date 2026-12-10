/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.config.guard;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import org.febit.libci.platform.common.domain.pipeline.PipelineStatus;

import jakarta.validation.constraints.NotNull;

import java.time.Duration;

@Validated
@ConfigurationProperties(prefix = "app.guard.delay", ignoreUnknownFields = false)
public record GuardDelayProps(
        @NotNull
        Duration stuckRunningDelay,

        @NotNull
        Duration jobRunningDelay,

        @NotNull
        Duration jobCancelingDelay,

        @NotNull
        Duration jobScheduleDelay,

        @NotNull
        Duration jobHeartbeatDelay,

        @NotNull
        Duration runnerHeartbeatDelay,

        @NotNull
        Duration cleanupHold,

        @NotNull
        Duration cleanupHoldNonSuccess,

        @NotNull
        Duration orphanMaxAge,

        @NotNull
        Duration delayedJobStuckDelay
) {

    public Duration cleanupHoldFor(PipelineStatus status) {
        return status == PipelineStatus.SUCCESS ? cleanupHold : cleanupHoldNonSuccess;
    }
}
