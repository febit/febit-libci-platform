/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.api;

import org.febit.lang.protocol.BusinessException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.febit.libci.platform.common.domain.job.JobAttemptStatus;
import org.febit.libci.platform.common.domain.stub.JobAttemptStub;
import org.febit.libci.platform.runner.coordinator.config.JobTraceProps;
import org.febit.libci.platform.runner.coordinator.model.job.JobUpdateForm;
import org.febit.libci.platform.runner.coordinator.repository.JobAttemptRepo;
import org.febit.libci.platform.runner.coordinator.service.JobAuthing;
import org.febit.libci.platform.runner.coordinator.service.JobReportService;

import jakarta.servlet.http.HttpServletResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class JobApiTest {

    @Mock
    private JobReportService jobReportService;
    @Mock
    private JobAuthing jobAuthing;
    @Mock
    private JobTraceProps props;
    @Mock
    private JobAttemptRepo attemptRepo;
    @Mock
    private HttpServletResponse response;
    @InjectMocks
    private JobApi api;

    @Test
    void updateAsksRunnerToRetryWhenTerminalReportWasNotApplied() {
        var attempt = new JobAttemptStub(11L, 1, 2, 1);
        when(jobAuthing.verifyWritable(11L)).thenReturn(attempt);
        when(jobReportService.update(any(), eq(attempt), any()))
                .thenReturn(new JobReportService.ReportOutcome.Retryable("CAS_FAILED", "cas failed"));
        when(attemptRepo.requireStatus(11L, attempt.attempt())).thenReturn(JobAttemptStatus.RUNNING);

        var result = api.update(11L, JobUpdateForm.builder().build());

        assertEquals(202, result.status());
        assertEquals("JOB_REPORT_PENDING", result.code());
        assertTrue(result.getMessage().contains("CAS_FAILED"));
        assertTrue(result.getMessage().contains("cas failed"));
    }

    @Test
    void updateReturnsOkWhenTerminalReportWasApplied() {
        var attempt = new JobAttemptStub(11L, 1, 2, 1);
        when(jobAuthing.verifyWritable(11L)).thenReturn(attempt);
        when(jobReportService.update(any(), eq(attempt), any()))
                .thenReturn(JobReportService.ReportOutcome.applied());
        when(attemptRepo.requireStatus(11L, attempt.attempt())).thenReturn(JobAttemptStatus.SUCCESS);

        var result = api.update(11L, JobUpdateForm.builder().build());

        assertTrue(result.isSuccess());
        assertEquals(200, result.status());
    }

    @Test
    void updateFailsFastOnInternalReportFailure() {
        var attempt = new JobAttemptStub(11L, 1, 2, 1);
        when(jobAuthing.verifyWritable(11L)).thenReturn(attempt);
        when(jobReportService.update(any(), eq(attempt), any()))
                .thenReturn(new JobReportService.ReportOutcome.Failed("INTERNAL_ERROR", "boom"));
        when(attemptRepo.requireStatus(11L, attempt.attempt())).thenReturn(JobAttemptStatus.RUNNING);

        var thrown = assertThrows(BusinessException.class, () -> api.update(11L, JobUpdateForm.builder().build()));
        assertTrue(thrown.getMessage().contains("INTERNAL_ERROR"));
        assertTrue(thrown.getMessage().contains("boom"));
    }
}
