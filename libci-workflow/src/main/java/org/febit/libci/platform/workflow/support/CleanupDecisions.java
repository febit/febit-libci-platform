/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.support;

import lombok.experimental.UtilityClass;
import org.jspecify.annotations.Nullable;

import java.time.Duration;
import java.time.Instant;

/**
 * Pure cleanup decisions, extracted from {@code PipelineCleanupCoordinator} so the hold-window rule
 * can be unit-tested without an etcd client or scheduler.
 */
@UtilityClass
public class CleanupDecisions {

    /**
     * A terminal pipeline is eligible for sweeping only once its hold window has fully elapsed.
     * A terminal entry without a completion time is never treated as expired and is retried next cycle.
     */
    public static boolean isHoldExpired(@Nullable Instant completedAt, Instant now, Duration hold) {
        if (completedAt == null) {
            return false;
        }
        return Duration.between(completedAt, now).compareTo(hold) >= 0;
    }
}
