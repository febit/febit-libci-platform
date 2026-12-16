/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.lifecycle;

import org.springframework.stereotype.Component;

import org.febit.libci.platform.common.domain.job.JobAttemptStatus;
import org.febit.libci.platform.common.domain.operation.Actor;
import org.febit.libci.platform.common.domain.pipeline.PipelineStatus;
import org.febit.libci.platform.common.domain.stage.StageStatus;
import org.febit.libci.platform.common.domain.stub.RunnerStub;
import org.febit.libci.platform.common.domain.workflow.StageFate;
import org.febit.libci.platform.workflow.contract.state.JobState;
import org.febit.libci.platform.workflow.contract.state.PipelineState;
import org.febit.libci.platform.workflow.contract.state.StageState;

import org.jspecify.annotations.Nullable;

import java.time.Instant;

@Component
@lombok.RequiredArgsConstructor
public class StateEnricher {

    private final Actor actor;

    public PipelineState advance(PipelineState prev, PipelineStatus target) {
        return advance(prev, target, prev.stageIid());
    }

    public PipelineState advance(PipelineState prev, PipelineStatus target, int stageIid) {
        var now = Instant.now();
        var builder = prev.toBuilder()
                .status(target)
                .stageIid(stageIid);

        if (target.isTerminal()) {
            if (prev.completedAt() == null) {
                builder.completedAt(now);
            }
        } else {
            builder.completedAt(null);
        }
        if (prev.startedAt() == null) {
            builder.startedAt(now);
        }
        if (target != prev.status() && target == PipelineStatus.CANCELING) {
            builder.canceledBy(currentIdentifier());
        }
        return builder.build();
    }

    public StageState advance(StageState prev, StageStatus target, StageFate fate) {
        var now = Instant.now();
        var builder = prev.toBuilder()
                .status(target)
                .fate(fate);
        switch (target) {
            case WAITING -> builder.startedAt(null).completedAt(null);
            case RUNNING -> {
                if (prev.startedAt() == null) {
                    builder.startedAt(now);
                }
                builder.completedAt(null);
            }
            case CANCELING, SKIPPED, CANCELED, FAILED, SUCCESS -> {
                if (prev.startedAt() == null) {
                    builder.startedAt(now);
                }
                if (target.isTerminal()) {
                    builder.completedAt(now);
                }
            }
            default -> throw new IllegalStateException("Unknown target: " + target);
        }
        return builder.build();
    }

    public JobState onSchedule(JobState prev) {
        return prev.toBuilder()
                .status(JobAttemptStatus.SCHEDULED)
                .scheduledAt(Instant.now())
                .build();
    }

    public JobState onManualConfirm(JobState prev) {
        var now = Instant.now();
        return prev.toBuilder()
                .status(JobAttemptStatus.SCHEDULED)
                .scheduledAt(now)
                .manualConfirmedAt(now)
                .manualConfirmedBy(currentIdentifier())
                .build();
    }

    public JobState onDelay(JobState prev, Instant delayedUntil) {
        return prev.toBuilder()
                .status(JobAttemptStatus.DELAYED)
                .delayedUntil(delayedUntil)
                .build();
    }

    public JobState onManual(JobState prev) {
        return prev.toBuilder()
                .status(JobAttemptStatus.MANUAL)
                .build();
    }

    public JobState onSkip(JobState prev, String reason) {
        return prev.toBuilder()
                .status(JobAttemptStatus.SKIPPED)
                .completedAt(Instant.now())
                .result(JobState.Result.ofReason(reason))
                .build();
    }

    public JobState onClaim(JobState prev, RunnerStub runner) {
        return prev.toBuilder()
                .runnerId(runner.id())
                .status(JobAttemptStatus.RUNNING)
                .startedAt(Instant.now())
                .build();
    }

    public JobState onCanceling(JobState prev) {
        return prev.toBuilder()
                .status(JobAttemptStatus.CANCELING)
                .canceledBy(currentIdentifier())
                .build();
    }

    public JobState onCanceled(JobState prev, String reason) {
        return prev.toBuilder()
                .status(JobAttemptStatus.CANCELED)
                .completedAt(Instant.now())
                .result(JobState.Result.ofReason(reason))
                .canceledBy(currentIdentifier())
                .build();
    }

    public JobState onRecoverSkipped(JobState prev) {
        return prev.toBuilder()
                .status(JobAttemptStatus.CREATED)
                .result(null)
                .completedAt(null)
                .build();
    }

    public JobState onReportTerminal(
            JobState prev,
            JobAttemptStatus target,
            JobState.Result result,
            Instant completedAt
    ) {
        return prev.toBuilder()
                .status(target)
                .completedAt(completedAt)
                .result(result)
                .build();
    }

    private @Nullable String currentIdentifier() {
        var current = actor.unwrap();
        return current != null ? current.identifier() : null;
    }
}
