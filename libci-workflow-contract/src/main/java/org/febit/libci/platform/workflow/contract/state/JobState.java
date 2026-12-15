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
        @lombok.With
        @Nullable Instant manualConfirmedAt,
        @lombok.With
        @Nullable String manualConfirmedBy,
        @lombok.With
        @Nullable String canceledBy,
        @Nullable Instant completedAt,

        @Nullable Duration delayDuration,
        @Nullable Instant delayedUntil
) {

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

    public static JobState createRetry(JobState refer) {
        var now = Instant.now();
        return builder()
                .attempt(refer.attempt() + 1)
                .status(JobAttemptStatus.CREATED)
                .manualConfirmedAt(now)
                .when(refer.when())
                .delayDuration(refer.delayDuration())
                .jobId(refer.jobId())
                .jobIid(refer.jobIid())
                .stageIid(refer.stageIid())
                .retryMax(refer.retryMax())
                .dependencies(refer.dependencies())
                .dependents(refer.dependents())
                .initiatedAt(now)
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

    public JobState toSkipped(String reason) {
        return toBuilder()
                .status(JobAttemptStatus.SKIPPED)
                .completedAt(Instant.now())
                .result(Result.ofReason(reason))
                .build();
    }

    public JobState toCanceling() {
        return toBuilder()
                .status(JobAttemptStatus.CANCELING)
                .build();
    }

    public JobState toCanceled(String reason) {
        return toBuilder()
                .status(JobAttemptStatus.CANCELED)
                .completedAt(Instant.now())
                .result(Result.ofReason(reason))
                .build();
    }

    public JobState toCancelRequested(String reason) {
        return status() == JobAttemptStatus.RUNNING
                ? toCanceling()
                : toCanceled(reason);
    }

    public JobState toScheduled() {
        return toBuilder()
                .status(JobAttemptStatus.SCHEDULED)
                .scheduledAt(Instant.now())
                .build();
    }

    public JobState toDelayed(Instant delayedUntil) {
        return toBuilder()
                .status(JobAttemptStatus.DELAYED)
                .delayedUntil(delayedUntil)
                .build();
    }

    public JobState toManual() {
        return toBuilder()
                .status(JobAttemptStatus.MANUAL)
                .build();
    }

    public JobState recoverSkipped() {
        return toBuilder()
                .status(JobAttemptStatus.CREATED)
                .result(null)
                .completedAt(null)
                .build();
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

    @lombok.Builder(
            builderClassName = "Builder"
    )
    public record Result(
            boolean failureAllowed,
            boolean shouldRetry,
            @Nullable Integer exitCode,
            @Nullable String failureReason,
            @Nullable String checksum,
            @Nullable Long sizeBytes
    ) {

        public static Result ofReason(@Nullable String reason) {
            return Result.builder()
                    .failureAllowed(false)
                    .shouldRetry(false)
                    .failureReason(reason)
                    .build();
        }
    }

}
