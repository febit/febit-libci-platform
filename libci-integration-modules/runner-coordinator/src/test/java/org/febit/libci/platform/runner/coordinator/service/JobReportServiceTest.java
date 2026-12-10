/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.service;

import org.febit.lang.protocol.BusinessException;
import org.febit.lang.protocol.IResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.febit.libci.platform.common.domain.stub.JobAttemptStub;
import org.febit.libci.platform.common.domain.stub.JobStub;
import org.febit.libci.platform.common.domain.stub.RunnerStub;
import org.febit.libci.platform.runner.coordinator.component.WorkflowHeartbeat;
import org.febit.libci.platform.runner.coordinator.model.job.JobUpdateForm;
import org.febit.libci.platform.workflow.client.WfJobApi;

import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class JobReportServiceTest {

    private static final RunnerStub RUNNER = RunnerStub.of(1L);
    private static final JobAttemptStub ATTEMPT = JobAttemptStub.of(JobStub.of(10L, 1, 7), 2);
    private static final String CHECKSUM = "crc32:3610a686";

    @Mock
    private WorkflowHeartbeat heartbeat;
    @Mock
    private TraceService traceService;
    @Mock
    private WfJobApi jobApi;
    @InjectMocks
    private JobReportService service;

    private static JobUpdateForm terminal(Long bytesize, String checksum) {
        return JobUpdateForm.builder()
                .state(JobUpdateForm.JobState.SUCCESS)
                .output(JobUpdateForm.TraceOutput.builder()
                        .bytesize(bytesize)
                        .checksum(checksum)
                        .build())
                .build();
    }

    @Test
    void forwardsTheReportWhenStoredTraceMatches() throws IOException {
        when(traceService.stateOf(ATTEMPT)).thenReturn(new TraceService.StoredTrace(5, CHECKSUM));
        when(jobApi.report(any())).thenReturn(IResponse.ok());

        assertEquals(JobReportService.ReportOutcome.applied(), service.update(RUNNER, ATTEMPT, terminal(5L, CHECKSUM)));

        verify(jobApi).report(any());
    }

    @Test
    void marksReportConflictAsRetryable() throws IOException {
        when(traceService.stateOf(ATTEMPT)).thenReturn(new TraceService.StoredTrace(5, CHECKSUM));
        when(jobApi.report(any())).thenReturn(IResponse.failed(409, "LIFECYCLE_JOB_CAS_FAILED", "cas conflict"));

        assertEquals(
                new JobReportService.ReportOutcome.Retryable("LIFECYCLE_JOB_CAS_FAILED", "cas conflict"),
                service.update(RUNNER, ATTEMPT, terminal(5L, CHECKSUM))
        );
    }

    @Test
    void marksOtherReportFailuresAsFailed() throws IOException {
        when(traceService.stateOf(ATTEMPT)).thenReturn(new TraceService.StoredTrace(5, CHECKSUM));
        when(jobApi.report(any())).thenReturn(IResponse.failed(500, "INTERNAL_ERROR", "boom"));

        assertEquals(
                new JobReportService.ReportOutcome.Failed("INTERNAL_ERROR", "boom"),
                service.update(RUNNER, ATTEMPT, terminal(5L, CHECKSUM))
        );
    }

    @Test
    void rejectsChecksumMismatchWithoutReporting() throws IOException {
        when(traceService.stateOf(ATTEMPT)).thenReturn(new TraceService.StoredTrace(5, CHECKSUM));

        assertThatThrownBy(() -> service.update(RUNNER, ATTEMPT, terminal(5L, "crc32:deadbeef")))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Trace checksum mismatch");

        verify(traceService).reset(ATTEMPT);
        verifyNoInteractions(jobApi);
    }

    @Test
    void rejectsSizeMismatchWithoutReporting() throws IOException {
        when(traceService.stateOf(ATTEMPT)).thenReturn(new TraceService.StoredTrace(5, CHECKSUM));

        assertThatThrownBy(() -> service.update(RUNNER, ATTEMPT, terminal(4L, CHECKSUM)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Trace size mismatch");

        verify(traceService).reset(ATTEMPT);
        verifyNoInteractions(jobApi);
    }
}
