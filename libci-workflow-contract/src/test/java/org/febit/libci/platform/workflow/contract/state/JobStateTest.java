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
    void retryAndFailureAllowedFollowResult() {
        var failing = base().toBuilder()
                .result(new Result(true, true, 1, "r", "cs", 10L)).build();
        assertThat(failing.shouldRetry()).isTrue();
        assertThat(failing.failureAllowed()).isTrue();

        var solid = base().toBuilder().result(Result.ofReason("x")).build();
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
