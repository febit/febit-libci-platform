/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.api;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.febit.lang.protocol.BusinessException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.febit.libci.platform.common.domain.job.JobAttemptStatus;
import org.febit.libci.platform.common.domain.stub.JobAttemptStub;
import org.febit.libci.platform.common.domain.stub.JobStub;
import org.febit.libci.platform.common.domain.stub.RunnerStub;
import org.febit.libci.platform.workflow.component.etcd.HeartbeatLease;
import org.febit.libci.platform.workflow.contract.model.JobClaimResult;
import org.febit.libci.platform.workflow.contract.model.JobReport;
import org.febit.libci.platform.workflow.contract.model.LifecycleErrors;
import org.febit.libci.platform.workflow.contract.model.LifecycleResult;
import org.febit.libci.platform.workflow.contract.model.ScheduledJobPage;
import org.febit.libci.platform.workflow.contract.state.JobState;
import org.febit.libci.platform.workflow.contract.state.PipelineState;
import org.febit.libci.platform.workflow.contract.state.StageState;
import org.febit.libci.platform.workflow.lifecycle.JobLifecycle;
import org.febit.libci.platform.workflow.lifecycle.Lifecycle;
import org.febit.libci.platform.workflow.lifecycle.PipelineLifecycle;
import org.febit.libci.platform.workflow.service.JobAttemptCache;
import org.febit.libci.platform.workflow.store.JobStore;
import org.febit.libci.platform.workflow.store.ScheduledJobScanner;
import org.febit.libci.platform.workflow.support.LifecycleMetrics;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class JobApiTest {

    private static final long JOB_ID = 10L;
    private static final int ATTEMPT = 1;

    @Mock
    private JobAttemptCache cache;
    @Mock
    private Lifecycle<PipelineState, StageState, JobState> lifecycle;
    @Mock
    private JobLifecycle<PipelineState, StageState, JobState> jobLifecycle;
    @Mock
    private PipelineLifecycle<PipelineState, StageState, JobState> pipelineLifecycle;
    @Mock
    private JobStore jobStore;
    @Mock
    private HeartbeatLease<JobStub> heartbeatLease;
    @Mock
    private ScheduledJobScanner scheduledJobScanner;

    private final SimpleMeterRegistry registry = new SimpleMeterRegistry();
    private JobApi api;

    @BeforeEach
    void setUp() {
        lenient().when(lifecycle.job()).thenReturn(jobLifecycle);
        lenient().when(lifecycle.pipeline()).thenReturn(pipelineLifecycle);
        api = new JobApi(lifecycle, jobStore, scheduledJobScanner,
                cache, new LifecycleMetrics(registry));
    }

    private static JobAttemptStub stub() {
        return new JobAttemptStub(10L, 1, 2, 1);
    }

    private static JobStub job() {
        return JobStub.of(10L, 1, 2);
    }

    private JobAttemptStub givenStub() {
        var stub = stub();
        when(cache.stub(JOB_ID, ATTEMPT)).thenReturn(stub);
        return stub;
    }

    @Test
    void claimDelegatesToLifecycleClaim() {
        var stub = givenStub();
        var runner = RunnerStub.of(77L);
        when(jobLifecycle.claim(stub, runner)).thenReturn(JobClaimResult.Rejected.NOT_FOUND);

        var result = api.claim(JOB_ID, ATTEMPT, 77L);

        assertTrue(result.isSuccess());
        verify(jobLifecycle).claim(stub, runner);
    }

    @Test
    void reportDelegatesToLifecycleComplete() {
        var report = JobReport.builder()
                .stub(stub())
                .status(JobAttemptStatus.SUCCESS)
                .completedAt(Instant.now())
                .build();
        when(jobLifecycle.complete(report)).thenReturn(LifecycleResult.ok());

        var result = api.report(report);

        assertTrue(result.isSuccess());
        verify(jobLifecycle).complete(report);
    }

    @Test
    void heartbeatTouchesJobLease() {
        when(jobStore.heartbeat()).thenReturn(heartbeatLease);

        var result = api.heartbeat(10L, 1, 2);

        assertTrue(result.isSuccess());
        verify(heartbeatLease).touch(JobStub.of(10L, 1, 2));
    }

    @Test
    void cancelReturnsOkWhenLifecycleSucceeds() {
        var stub = givenStub();
        when(jobLifecycle.cancel(stub, "reason")).thenReturn(LifecycleResult.ok());
        var before = canceledManualCount();

        var result = api.cancel(JOB_ID, ATTEMPT, "reason");

        assertTrue(result.isSuccess());
        assertEquals(before + 1, canceledManualCount());
    }

    @Test
    void cancelReturnsFailedResultWhenLifecycleFails() {
        var stub = givenStub();
        when(jobLifecycle.cancel(stub, "reason")).thenReturn(LifecycleResult.failed(
                LifecycleErrors.LIFECYCLE_JOB_CANCEL_INTERNAL_ERROR, "nope"));
        var before = canceledManualCount();

        var result = api.cancel(JOB_ID, ATTEMPT, "reason");

        assertTrue(result.isFailed());
        assertEquals("LIFECYCLE_JOB_CANCEL_INTERNAL_ERROR", result.getCode());
        assertEquals(before, canceledManualCount());
    }

    @Test
    void cancelThrowsWhenLifecycleThrows() {
        var stub = givenStub();
        when(jobLifecycle.cancel(stub, "reason")).thenThrow(new IllegalStateException("boom"));

        var error = assertThrows(BusinessException.class, () -> api.cancel(JOB_ID, ATTEMPT, "reason"));

        assertEquals("LIFECYCLE_JOB_CANCEL_INTERNAL_ERROR", error.getCode());
    }

    @Test
    void retryReturnsFirstAttemptWhenLifecycleSucceeds() {
        var attempted = new JobAttemptStub(10L, 1, 2, 2);
        givenStub();
        when(pipelineLifecycle.retry(job().pipeline(), List.of(job())))
                .thenReturn(LifecycleResult.ok(List.of(attempted)));
        var manualBefore = manualRetriedCount();
        var pipelineBefore = retriedCount();

        var result = api.retry(JOB_ID, ATTEMPT);

        assertTrue(result.isSuccess());
        assertEquals(attempted, result.getData());
        assertEquals(manualBefore + 1, manualRetriedCount());
        assertEquals(pipelineBefore + 1, retriedCount());
    }

    @Test
    void retryFailedDoesNotCount() {
        givenStub();
        when(pipelineLifecycle.retry(job().pipeline(), List.of(job())))
                .thenReturn(LifecycleResult.failed(
                        LifecycleErrors.LIFECYCLE_JOB_CAS_FAILED, "nope"));
        var manualBefore = manualRetriedCount();
        var pipelineBefore = retriedCount();

        api.retry(JOB_ID, ATTEMPT);

        assertEquals(manualBefore, manualRetriedCount());
        assertEquals(pipelineBefore, retriedCount());
    }

    @Test
    void retryReturnsFailedResultWhenLifecycleFails() {
        givenStub();
        when(pipelineLifecycle.retry(job().pipeline(), List.of(job())))
                .thenReturn(LifecycleResult.failed(
                        LifecycleErrors.LIFECYCLE_JOB_CAS_FAILED, "nope"));

        var result = api.retry(JOB_ID, ATTEMPT);

        assertTrue(result.isFailed());
        assertEquals("LIFECYCLE_JOB_CAS_FAILED", result.getCode());
    }

    @Test
    void retryReturnsOkWithNullDataWhenLifecycleReturnsNullData() {
        givenStub();
        when(pipelineLifecycle.retry(job().pipeline(), List.of(job())))
                .thenReturn(LifecycleResult.ok((List<JobAttemptStub>) null));

        var result = api.retry(JOB_ID, ATTEMPT);

        assertTrue(result.isSuccess());
        assertFalse(result.isPresent());
    }

    @Test
    void cancelPropagatesBusinessException() {
        var stub = givenStub();
        when(jobLifecycle.cancel(stub, "reason"))
                .thenThrow(LifecycleErrors.LIFECYCLE_JOB_NOT_FOUND.exception("Job state not found: {0}", stub));

        var ex = assertThrows(BusinessException.class, () -> api.cancel(JOB_ID, ATTEMPT, "reason"));

        assertEquals(404, ex.getStatus());
    }

    @Test
    void manualConfirmReturnsLifecycleFailure() {
        var stub = givenStub();
        when(jobLifecycle.confirmManual(stub)).thenReturn(LifecycleResult.failed(
                LifecycleErrors.LIFECYCLE_JOB_DISALLOWED_BY_STATE,
                "Operation not allowed in the job's current state: SCHEDULED"));

        var result = api.manualConfirm(JOB_ID, ATTEMPT);

        assertEquals(422, result.getStatus());
        assertEquals("LIFECYCLE_JOB_DISALLOWED_BY_STATE", result.getCode());
    }

    @Test
    void manualCancelCountsCanceledManual() {
        var stub = givenStub();
        when(jobLifecycle.cancel(stub, "canceled by manual api")).thenReturn(LifecycleResult.ok());
        var before = canceledManualCount();

        var result = api.manualCancel(JOB_ID, ATTEMPT);

        assertTrue(result.isSuccess());
        assertEquals(before + 1, canceledManualCount());
    }

    @Test
    void manualCancelReturnsLifecycleFailure() {
        var stub = givenStub();
        when(jobLifecycle.cancel(stub, "canceled by manual api")).thenReturn(LifecycleResult.failed(
                LifecycleErrors.LIFECYCLE_JOB_DISALLOWED_BY_STATE,
                "Operation not allowed in the job's current state: SUCCESS"));
        var before = canceledManualCount();

        var result = api.manualCancel(JOB_ID, ATTEMPT);

        assertEquals(422, result.getStatus());
        assertEquals("LIFECYCLE_JOB_DISALLOWED_BY_STATE", result.getCode());
        assertEquals(before, canceledManualCount());
    }

    @Test
    void scheduledReturnsPage() {
        var page = new ScheduledJobPage(List.of(), null, 100L);
        when(scheduledJobScanner.page(null, 10)).thenReturn(page);

        var result = api.scheduled(null, 10);

        assertTrue(result.isSuccess());
        assertEquals(page, result.getData());
    }

    @Test
    void scheduledReturnsFailedResponseWhenScannerThrows() {
        when(scheduledJobScanner.page(null, 10)).thenThrow(new IllegalStateException("boom"));

        var result = api.scheduled(null, 10);

        assertEquals(503, result.getStatus());
        assertEquals("LIFECYCLE_JOB_SCAN_FAILED", result.getCode());
        assertEquals("Failed to scan scheduled jobs", result.getMessage());
    }

    private double counter(String name) {
        var found = registry.find(name).counter();
        return found == null ? 0.0 : found.count();
    }

    private double canceledManualCount() {
        return counter("lifecycle.job.canceled.manual");
    }

    private double manualRetriedCount() {
        return counter("lifecycle.job.retry.manual");
    }

    private double retriedCount() {
        return counter("lifecycle.pipeline.retry");
    }
}
