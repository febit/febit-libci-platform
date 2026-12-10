/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.contract.state;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.domain.job.JobAttemptStatus;
import org.febit.libci.platform.common.domain.job.RunWhen;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class JobStateTest {

    private static JobState base() {
        return JobState.builder()
                .jobId(1L)
                .stageIid(1)
                .jobIid(1)
                .attempt(1)
                .status(JobAttemptStatus.CREATED)
                .retryMax(0)
                .dependencies(List.of())
                .dependents(List.of())
                .when(RunWhen.ON_SUCCESS)
                .initiatedAt(Instant.now())
                .build();
    }

    @Test
    void waitManualConfirmOnlyWhenManualAndUnconfirmed() {
        assertThat(base().toBuilder().status(JobAttemptStatus.MANUAL).build().isAwaitingManualConfirm()).isTrue();
        assertThat(base().toBuilder().status(JobAttemptStatus.MANUAL)
                .manualConfirmedAt(Instant.now()).build().isAwaitingManualConfirm()).isFalse();
        assertThat(base().isAwaitingManualConfirm()).isFalse();
    }

    @Test
    void needsManualConfirmWhenManualAndUnconfirmed() {
        assertThat(base().toBuilder().when(RunWhen.MANUAL).build().needsManualConfirm()).isTrue();
        assertThat(base().toBuilder().when(RunWhen.MANUAL)
                .manualConfirmedAt(Instant.now()).build().needsManualConfirm()).isFalse();
        assertThat(base().needsManualConfirm()).isFalse();
    }

    @Test
    void cancelRequestedRoutesToCancelingOrCanceled() {
        var canceling = base().toBuilder().status(JobAttemptStatus.RUNNING).build().toCancelRequested("r");
        assertThat(canceling.status()).isEqualTo(JobAttemptStatus.CANCELING);

        var canceled = base().toBuilder().status(JobAttemptStatus.CREATED).build().toCancelRequested("r");
        assertThat(canceled.status()).isEqualTo(JobAttemptStatus.CANCELED);
        assertThat(canceled.completedAt()).isNotNull();
    }

    @Test
    void createRetryBumpsAttemptAndResetsStatus() {
        var refer = base().toBuilder().attempt(3).status(JobAttemptStatus.FAILED).retryMax(2).build();
        var retry = JobState.createRetry(refer);
        assertThat(retry.attempt()).isEqualTo(4);
        assertThat(retry.status()).isEqualTo(JobAttemptStatus.CREATED);
        assertThat(retry.manualConfirmedAt()).isNotNull();
        assertThat(retry.jobId()).isEqualTo(1L);
        assertThat(retry.retryMax()).isEqualTo(2);
        assertThat(retry.when()).isEqualTo(RunWhen.ON_SUCCESS);
    }

    @Test
    void skippedAndCanceledCarryResultAndCompletion() {
        var skipped = base().toSkipped("boom");
        assertThat(skipped.status()).isEqualTo(JobAttemptStatus.SKIPPED);
        assertThat(skipped.completedAt()).isNotNull();
        assertThat(skipped.result().failureReason()).isEqualTo("boom");

        var canceled = base().toCanceled("stop");
        assertThat(canceled.status()).isEqualTo(JobAttemptStatus.CANCELED);
        assertThat(canceled.result().failureReason()).isEqualTo("stop");
    }

    @Test
    void recoverSkippedResetsToCreated() {
        var recovered = base().toSkipped("boom").recoverSkipped();
        assertThat(recovered.status()).isEqualTo(JobAttemptStatus.CREATED);
        assertThat(recovered.result()).isNull();
        assertThat(recovered.completedAt()).isNull();
    }

    @Test
    void scheduledSetsScheduledAt() {
        var scheduled = base().toScheduled();
        assertThat(scheduled.status()).isEqualTo(JobAttemptStatus.SCHEDULED);
        assertThat(scheduled.scheduledAt()).isNotNull();
    }

    @Test
    void delayedSetsDelayedUntil() {
        var until = Instant.now().plusSeconds(60);
        var delayed = base().toDelayed(until);
        assertThat(delayed.status()).isEqualTo(JobAttemptStatus.DELAYED);
        assertThat(delayed.delayedUntil()).isEqualTo(until);
    }

    @Test
    void retryAndFailureAllowedFollowResult() {
        var failing = base().toBuilder()
                .result(new JobState.Result(true, true, 1, "r", "cs", 10L)).build();
        assertThat(failing.shouldRetry()).isTrue();
        assertThat(failing.failureAllowed()).isTrue();

        var solid = base().toBuilder().result(JobState.Result.ofReason("x")).build();
        assertThat(solid.shouldRetry()).isFalse();
        assertThat(solid.failureAllowed()).isFalse();
    }

    @Test
    void terminalCancelableSkippableScheduledDelegateToStatus() {
        assertThat(base().toBuilder().status(JobAttemptStatus.SUCCESS).build().isTerminal()).isTrue();
        assertThat(base().toBuilder().status(JobAttemptStatus.SUCCESS).build().isCancelable()).isFalse();
        assertThat(base().toBuilder().status(JobAttemptStatus.SUCCESS).build().isSkippable()).isFalse();
        assertThat(base().toBuilder().status(JobAttemptStatus.CREATED).build().isCancelable()).isTrue();
        assertThat(base().toBuilder().status(JobAttemptStatus.CREATED).build().isSkippable()).isTrue();
        assertThat(base().toBuilder().status(JobAttemptStatus.SCHEDULED).build().isScheduled()).isTrue();
    }
}
