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
import org.febit.libci.platform.common.domain.stub.JobStub;
import org.febit.libci.platform.runner.coordinator.config.JobTraceProps;
import org.febit.libci.platform.runner.coordinator.repository.JobAttemptRepo;
import org.febit.libci.platform.runner.coordinator.service.JobAuthing;
import org.febit.libci.platform.runner.coordinator.service.TracePatchResult;
import org.febit.libci.platform.runner.coordinator.service.TraceService;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class JobTraceApiTest {

    private static final long JOB_ID = 10L;
    private static final JobAttemptStub ATTEMPT = JobAttemptStub.of(JobStub.of(JOB_ID, 1, 7), 2);

    @Mock
    private TraceService service;
    @Mock
    private JobAuthing jobAuthing;
    @Mock
    private JobTraceProps props;
    @Mock
    private JobAttemptRepo attemptRepo;
    @Mock
    private HttpServletResponse response;

    @InjectMocks
    private JobTraceApi api;

    @Test
    void patchWritesRangeForAppendedChunk() throws IOException {
        when(jobAuthing.verifyWritable(JOB_ID)).thenReturn(ATTEMPT);
        when(service.patch(eq(ATTEMPT), any(), any())).thenReturn(new TracePatchResult.Appended(7));
        when(attemptRepo.requireStatus(JOB_ID, ATTEMPT.attempt())).thenReturn(JobAttemptStatus.RUNNING);

        var result = api.patch(JOB_ID, null, "0-4", "hello".getBytes(StandardCharsets.UTF_8));

        assertTrue(result.isSuccess());
        verify(response).addHeader("Range", "0-7");
    }

    @Test
    void patchWritesRangeAndRejectsMismatchedOffset() throws IOException {
        when(jobAuthing.verifyWritable(JOB_ID)).thenReturn(ATTEMPT);
        when(service.patch(eq(ATTEMPT), any(), any()))
                .thenReturn(new TracePatchResult.RangeMismatch(5, 9));
        when(attemptRepo.requireStatus(JOB_ID, ATTEMPT.attempt())).thenReturn(JobAttemptStatus.CANCELING);

        assertThatThrownBy(() -> api.patch(JOB_ID, null, "9-10", "hi".getBytes(StandardCharsets.UTF_8)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Trace offset mismatch");

        verify(response).addHeader("Range", "0-5");
        verify(attemptRepo).requireStatus(JOB_ID, ATTEMPT.attempt());
    }
}
