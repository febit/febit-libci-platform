/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.support;

import org.springframework.stereotype.Component;

import org.febit.libci.platform.common.domain.job.JobAttemptStatus;
import org.febit.libci.platform.common.domain.operation.Actor;
import org.febit.libci.platform.common.domain.pipeline.PipelineStatus;
import org.febit.libci.platform.common.domain.stage.StageStatus;
import org.febit.libci.platform.common.domain.stub.RunnerStub;
import org.febit.libci.platform.common.domain.workflow.StageFate;
import org.febit.libci.platform.workflow.contract.state.JobState;
import org.febit.libci.platform.workflow.contract.state.PipelineState;
import org.febit.libci.platform.workflow.contract.state.Result;
import org.febit.libci.platform.workflow.contract.state.StageState;
import org.febit.libci.platform.workflow.lifecycle.StateTransitions;

import org.jspecify.annotations.Nullable;

import java.time.Instant;

@Component
@lombok.RequiredArgsConstructor
public class StateTransitionsImpl implements StateTransitions<PipelineState, StageState, JobState> {

    private final Actor actor;

    @Override
    public PipelineState advance(PipelineState prev, PipelineStatus target) {
        return advance(prev, target, prev.stageIid());
    }

    @Override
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

    @Override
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

    @Override
    public JobState onRetry(JobState prev) {
        var now = Instant.now();
        return prev.toBuilder()
                .attempt(prev.attempt() + 1)
                .status(JobAttemptStatus.CREATED)
                .manualConfirmedAt(now)
                .initiatedAt(now)
                .runnerId(null)
                .result(null)
                .scheduledAt(null)
                .startedAt(null)
                .manualConfirmedBy(null)
                .canceledBy(null)
                .completedAt(null)
                .delayedUntil(null)
                .build();
    }

    @Override
    public JobState onSchedule(JobState prev) {
        return prev.toBuilder()
                .status(JobAttemptStatus.SCHEDULED)
                .scheduledAt(Instant.now())
                .build();
    }

    @Override
    public JobState onManualConfirm(JobState prev) {
        var now = Instant.now();
        return prev.toBuilder()
                .status(JobAttemptStatus.SCHEDULED)
                .scheduledAt(now)
                .manualConfirmedAt(now)
                .manualConfirmedBy(currentIdentifier())
                .build();
    }

    @Override
    public JobState onDelay(JobState prev, Instant delayedUntil) {
        return prev.toBuilder()
                .status(JobAttemptStatus.DELAYED)
                .delayedUntil(delayedUntil)
                .build();
    }

    @Override
    public JobState onManual(JobState prev) {
        return prev.toBuilder()
                .status(JobAttemptStatus.MANUAL)
                .build();
    }

    @Override
    public JobState onSkip(JobState prev, String reason) {
        return prev.toBuilder()
                .status(JobAttemptStatus.SKIPPED)
                .completedAt(Instant.now())
                .result(Result.ofReason(reason))
                .build();
    }

    @Override
    public JobState onClaim(JobState prev, RunnerStub runner) {
        return prev.toBuilder()
                .runnerId(runner.id())
                .status(JobAttemptStatus.RUNNING)
                .startedAt(Instant.now())
                .build();
    }

    @Override
    public JobState onCanceling(JobState prev) {
        return prev.toBuilder()
                .status(JobAttemptStatus.CANCELING)
                .canceledBy(currentIdentifier())
                .build();
    }

    @Override
    public JobState onCanceled(JobState prev, String reason) {
        return prev.toBuilder()
                .status(JobAttemptStatus.CANCELED)
                .completedAt(Instant.now())
                .result(Result.ofReason(reason))
                .canceledBy(currentIdentifier())
                .build();
    }

    @Override
    public JobState onRecoverSkipped(JobState prev) {
        return prev.toBuilder()
                .status(JobAttemptStatus.CREATED)
                .result(null)
                .completedAt(null)
                .build();
    }

    @Override
    public JobState onReportTerminal(
            JobState prev,
            JobAttemptStatus target,
            Result result,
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
