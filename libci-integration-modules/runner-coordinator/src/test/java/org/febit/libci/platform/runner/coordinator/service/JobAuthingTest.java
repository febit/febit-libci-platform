/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.service;

import org.febit.lang.protocol.BusinessException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.common.domain.auth.AuthAttrs;
import org.febit.libci.platform.common.domain.auth.SubjectKind;
import org.febit.libci.platform.common.domain.job.JobAttemptStatus;
import org.febit.libci.platform.common.domain.stub.JobAttemptStub;
import org.febit.libci.platform.jmodel.po.JobAttemptPO;
import org.febit.libci.platform.runner.coordinator.repository.JobAttemptRepo;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The job token carries {@code jid}/{@code jattempt}; a missing pair is unauthorized, not "not found".
 */
@ExtendWith(MockitoExtension.class)
class JobAuthingTest {

    private static final long JOB_ID = 100L;
    private static final long RUNNER_ID = 9L;
    private static final JobAttemptStub STUB = new JobAttemptStub(10L, 1, 7, 2);

    @Mock
    private AppAuth auth;
    @Mock
    private JobAttemptRepo attemptRepo;

    @InjectMocks
    private JobAuthing authing;

    private void authAsJob() {
        when(auth.kind()).thenReturn(SubjectKind.RUNNER_JOB);
        when(auth.attrs()).thenReturn(AuthAttrs.builder()
                .jobId(JOB_ID)
                .jobAttempt(2)
                .build());
    }

    private static JobAttemptPO attempt(JobAttemptStatus status, boolean latest) {
        var po = new JobAttemptPO();
        po.setPipelineId(STUB.pipelineId());
        po.setStageIid(STUB.stageIid());
        po.setJobId(JOB_ID);
        po.setJobIid(STUB.jobIid());
        po.setAttempt(STUB.attempt());
        po.setStatus(status);
        po.setLatest(latest);
        po.setRunnerId(RUNNER_ID);
        return po;
    }

    @Test
    void verifyResolvesTheAttemptFromTheAuthAttrs() {
        authAsJob();
        when(attemptRepo.require(JOB_ID, 2)).thenReturn(attempt(JobAttemptStatus.RUNNING, true));

        assertEquals(STUB, authing.verify());
    }

    @Test
    void verifyRejectsATokenWithoutJobId() {
        when(auth.kind()).thenReturn(SubjectKind.RUNNER_JOB);
        when(auth.attrs()).thenReturn(AuthAttrs.builder().jobAttempt(2).build());

        assertThatThrownBy(() -> authing.verify())
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Unauthorized: job id is required");
    }

    @Test
    void verifyRejectsATokenWithoutAttempt() {
        when(auth.kind()).thenReturn(SubjectKind.RUNNER_JOB);
        when(auth.attrs()).thenReturn(AuthAttrs.builder().jobId(JOB_ID).build());

        assertThatThrownBy(() -> authing.verify())
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Unauthorized: job attempt id is required");
    }

    @Test
    void verifyRejectsANonJobToken() {
        when(auth.kind()).thenReturn(SubjectKind.RUNNER);

        assertThatThrownBy(() -> authing.verify())
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Forbidden: not a runner job token");
    }

    @Test
    void verifyRejectsASupersededAttempt() {
        authAsJob();
        when(attemptRepo.require(JOB_ID, 2)).thenReturn(attempt(JobAttemptStatus.FAILED, false));

        assertThatThrownBy(() -> authing.verify())
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Forbidden: job attempt superseded");
    }

    @Test
    void verifyWritableRejectsAFinishedAttempt() {
        authAsJob();
        when(attemptRepo.require(JOB_ID, 2)).thenReturn(attempt(JobAttemptStatus.SUCCESS, true));

        assertThatThrownBy(() -> authing.verifyWritable(JOB_ID))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Forbidden: job attempt already finished");
    }

    @Test
    void verifyWritableAcceptsACancelingAttempt() {
        authAsJob();
        when(attemptRepo.require(JOB_ID, 2)).thenReturn(attempt(JobAttemptStatus.CANCELING, true));

        assertEquals(STUB, authing.verifyWritable(JOB_ID));
    }

    @Test
    void verifyWithJobIdRejectsMismatchedJob() {
        authAsJob();

        assertThatThrownBy(() -> authing.verify(999L))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Forbidden: job id mismatch");
    }

    @Test
    void verifyWithJobIdAcceptsTheMatchingJob() {
        authAsJob();
        when(attemptRepo.require(JOB_ID, 2)).thenReturn(attempt(JobAttemptStatus.RUNNING, true));

        assertEquals(STUB, authing.verify(JOB_ID));
        verify(attemptRepo).require(JOB_ID, 2);
    }

    @Test
    void runnerComesFromTheTokenInsteadOfBeingTheSubject() {
        when(auth.sid()).thenReturn(RUNNER_ID);

        assertEquals(RUNNER_ID, authing.runner().id());
    }

    @Test
    void runnerIsRejectedWhenTheTokenDoesNotNameOne() {
        when(auth.sid()).thenReturn(null);

        assertThatThrownBy(() -> authing.runner())
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Unauthorized: runner id is required");
    }
}
