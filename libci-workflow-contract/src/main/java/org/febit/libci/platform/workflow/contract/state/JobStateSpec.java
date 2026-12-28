/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.contract.state;

import org.febit.libci.engine.model.plan.JobRelation;
import org.febit.libci.platform.common.domain.job.JobAttemptStatus;
import org.febit.libci.platform.common.domain.job.RunWhen;

import org.jspecify.annotations.Nullable;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

public interface JobStateSpec {

    Long jobId();

    Integer stageIid();

    Integer jobIid();

    Integer attempt();

    JobAttemptStatus status();

    @Nullable
    Long runnerId();

    Integer retryMax();

    @Nullable
    Result result();

    List<JobRelation> dependencies();

    List<JobRelation> dependents();

    RunWhen when();

    Instant initiatedAt();

    @Nullable
    Instant scheduledAt();

    @Nullable
    Instant startedAt();

    @Nullable
    Instant manualConfirmedAt();

    @Nullable
    String manualConfirmedBy();

    @Nullable
    String canceledBy();

    @Nullable
    Instant completedAt();

    @Nullable
    Duration delayDuration();

    @Nullable
    Instant delayedUntil();

    default boolean isAwaitingManualConfirm() {
        return status() == JobAttemptStatus.MANUAL && manualConfirmedAt() == null;
    }

    default boolean needsManualConfirm() {
        return when().isManual() && manualConfirmedAt() == null;
    }

    default boolean shouldRetry() {
        var r = result();
        return r != null && r.shouldRetry();
    }

    default boolean failureAllowed() {
        var r = result();
        return r != null && r.failureAllowed();
    }

    default boolean isSkippable() {
        return status().isSkippable();
    }

    default boolean isTerminal() {
        return status().isTerminal();
    }

    default boolean isCancelable() {
        return status().isCancelable();
    }

    default boolean isScheduled() {
        return status() == JobAttemptStatus.SCHEDULED;
    }
}
