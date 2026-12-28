/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.contract.state;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonInclude;

import org.febit.libci.engine.model.plan.JobRelation;
import org.febit.libci.platform.common.domain.job.JobAttemptStatus;
import org.febit.libci.platform.common.domain.job.RunWhen;
import org.febit.libci.platform.jmodel.po.JobAttemptPO;
import org.febit.libci.platform.jmodel.po.JobPlanPO;

import org.jspecify.annotations.Nullable;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

@lombok.Builder(
        toBuilder = true,
        builderClassName = "Builder"
)
@JsonInclude(JsonInclude.Include.NON_NULL)
public record JobState(
        @lombok.NonNull Long jobId,
        @lombok.NonNull Integer stageIid,
        @lombok.NonNull Integer jobIid,
        @lombok.NonNull Integer attempt,
        @lombok.NonNull JobAttemptStatus status,
        @Nullable Long runnerId,
        @lombok.NonNull Integer retryMax,

        @Nullable Result result,
        @lombok.NonNull List<JobRelation> dependencies,
        @lombok.NonNull List<JobRelation> dependents,

        @lombok.NonNull RunWhen when,
        @lombok.NonNull Instant initiatedAt,
        @Nullable Instant scheduledAt,
        @Nullable Instant startedAt,
        @Nullable Instant manualConfirmedAt,
        @Nullable String manualConfirmedBy,
        @Nullable String canceledBy,
        @Nullable Instant completedAt,

        @Nullable Duration delayDuration,
        @Nullable Instant delayedUntil
) implements JobStateSpec {

    public static JobState of(JobPlanPO job, JobAttemptPO attempt) {
        var attrs = job.getAttrs();
        var relations = job.getRelations();

        var jobIid = job.getIid();
        var dependencies = relations.stream()
                .filter(r -> r.job() == jobIid)
                .toList();
        var dependents = relations.stream()
                .filter(r -> r.dependsOn() == jobIid)
                .toList();

        var spec = job.getSpec();
        var when = RunWhen.of(spec.when());
        var delayDuration = when.isDelayed() && spec.startIn() != null
                ? spec.startIn().toDuration()
                : null;

        return JobState.builder()
                .attempt(attempt.getAttempt())
                .jobId(attempt.getJobId())
                .jobIid(attempt.getJobIid())
                .stageIid(attempt.getStageIid())
                .status(attempt.getStatus())
                .when(when)
                .retryMax(attrs.getRetryMax())
                .dependencies(dependencies)
                .dependents(dependents)
                .initiatedAt(attempt.getCreatedAt())
                .completedAt(attempt.getCompletedAt())
                .delayDuration(delayDuration)
                .delayedUntil(null)
                .build();
    }

    @JsonIgnore
    public boolean isAwaitingManualConfirm() {
        return status == JobAttemptStatus.MANUAL && manualConfirmedAt == null;
    }

    public boolean needsManualConfirm() {
        return when.isManual() && manualConfirmedAt == null;
    }

    public boolean shouldRetry() {
        return result != null && result.shouldRetry();
    }

    public boolean failureAllowed() {
        return result != null && result.failureAllowed();
    }

    @JsonIgnore
    public boolean isSkippable() {
        return status.isSkippable();
    }

    @JsonIgnore
    public boolean isTerminal() {
        return status.isTerminal();
    }

    @JsonIgnore
    public boolean isCancelable() {
        return status.isCancelable();
    }

    @JsonIgnore
    public boolean isScheduled() {
        return status == JobAttemptStatus.SCHEDULED;
    }

}
