/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.service;

import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;

import org.febit.libci.platform.common.domain.job.JobAttemptStatus;
import org.febit.libci.platform.common.domain.pipeline.PipelineStatus;
import org.febit.libci.platform.common.domain.stub.JobStub;
import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.jmodel.po.JobAttemptPO;
import org.febit.libci.platform.jmodel.po.PipelinePO;
import org.febit.libci.platform.jmodel.po.StagePO;
import org.febit.libci.platform.workflow.component.etcd.HeartbeatLease;
import org.febit.libci.platform.workflow.component.etcd.RuntimeStateUnreadableException;
import org.febit.libci.platform.workflow.config.LifecycleOrphanProps;
import org.febit.libci.platform.workflow.contract.model.LifecycleErrors;
import org.febit.libci.platform.workflow.model.state.PipelineStateRecord;
import org.febit.libci.platform.workflow.repository.JobAttemptRepo;
import org.febit.libci.platform.workflow.repository.PipelineRepo;
import org.febit.libci.platform.workflow.repository.StageRepo;
import org.febit.libci.platform.workflow.store.JobStore;
import org.febit.libci.platform.workflow.store.PipelineStore;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static org.febit.libci.platform.workflow.store.HeartbeatLeaseMocks.mockLease;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrphanTerminationServiceTest {

    private static final long PIPELINE_ID = 7L;
    private static final int STAGE_IID = 1;
    private static final int JOB_IID = 2;
    private static final Duration GRACE = Duration.ofMinutes(10);

    private static final PipelineStub STUB = PipelineStub.of(PIPELINE_ID);

    @Mock
    private PipelineStore pipelineStore;
    @Mock
    private JobStore jobStore;
    @Mock
    private PipelineRepo pipelineRepo;
    @Mock
    private StageRepo stageRepo;
    @Mock
    private JobAttemptRepo jobAttemptRepo;
    @Mock
    private PipelineTerminalActivity terminalActivity;
    @Mock
    private PlatformTransactionManager txManager;

    private OrphanTerminationService service;

    @BeforeEach
    void setUp() {
        lenient().when(txManager.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
        service = new OrphanTerminationService(
                pipelineStore,
                jobStore,
                pipelineRepo,
                stageRepo,
                jobAttemptRepo,
                terminalActivity,
                new LifecycleOrphanProps(GRACE),
                txManager
        );
    }

    @Test
    void returnsNotFoundWhenPipelineMissing() {
        when(pipelineRepo.find(STUB)).thenReturn(null);

        var result = service.cancel(STUB);

        assertTrue(result.isFailedWithStatus(LifecycleErrors.LIFECYCLE_PIPELINE_NOT_FOUND.getStatus()));
    }

    @Test
    void leavesTerminalPipelineUntouched() {
        when(pipelineRepo.find(STUB)).thenReturn(pipe(PipelineStatus.CANCELED, Instant.now()));

        var result = service.cancel(STUB);

        assertTrue(result.isSuccess());
        verifyNoInteractions(stageRepo, jobAttemptRepo, terminalActivity);
        verify(pipelineRepo, never()).cancelOrphan(any(), any());
    }

    @Test
    void refusesWhenRuntimeStateStillPresent() {
        when(pipelineRepo.find(STUB)).thenReturn(pipe(PipelineStatus.RUNNING, Instant.now().minus(GRACE)));
        when(pipelineStore.find(STUB)).thenReturn(mock(PipelineStateRecord.class));

        var result = service.cancel(STUB);

        assertTrue(result.isFailedWithStatus(LifecycleErrors.LIFECYCLE_PIPELINE_DISALLOWED_BY_RUNTIME_STATE.getStatus()));
        verify(pipelineRepo, never()).cancelOrphan(any(), any());
    }

    @Test
    void refusesWhenRuntimeStateUnreadable() {
        when(pipelineRepo.find(STUB)).thenReturn(pipe(PipelineStatus.RUNNING, Instant.now().minus(GRACE)));
        when(pipelineStore.find(STUB)).thenThrow(new RuntimeStateUnreadableException(
                "etcd unavailable", new StatusRuntimeException(Status.UNAVAILABLE)));

        var result = service.cancel(STUB);

        assertTrue(result.isFailedWithStatus(LifecycleErrors.LIFECYCLE_PIPELINE_RUNTIME_UNREADABLE.getStatus()));
        verify(pipelineRepo, never()).cancelOrphan(any(), any());
    }

    @Test
    void refusesWhenJobHeartbeatAlive() {
        var job = job(JobAttemptStatus.RUNNING, Instant.now().minus(GRACE).minusSeconds(60));
        when(pipelineRepo.find(STUB)).thenReturn(pipe(PipelineStatus.RUNNING, job.getUpdatedAt()));
        when(pipelineStore.find(STUB)).thenReturn(null);
        when(jobAttemptRepo.list(STUB)).thenReturn(List.of(job));
        var heartbeat = aliveHeartbeat(job, true);
        when(jobStore.heartbeat()).thenReturn(heartbeat);

        var result = service.cancel(STUB);

        assertTrue(result.isFailedWithStatus(LifecycleErrors.LIFECYCLE_PIPELINE_DISALLOWED_BY_RUNTIME_STATE.getStatus()));
        verify(pipelineRepo, never()).cancelOrphan(any(), any());
    }

    @Test
    void refusesWhenHeartbeatUnreadable() {
        var job = job(JobAttemptStatus.RUNNING, Instant.now().minus(GRACE).minusSeconds(60));
        when(pipelineRepo.find(STUB)).thenReturn(pipe(PipelineStatus.RUNNING, job.getUpdatedAt()));
        when(pipelineStore.find(STUB)).thenReturn(null);
        when(jobAttemptRepo.list(STUB)).thenReturn(List.of(job));
        var heartbeat = mockLease(JobStub.class);
        when(jobStore.heartbeat()).thenReturn(heartbeat);
        when(heartbeat.isAlive(any())).thenThrow(new RuntimeStateUnreadableException(
                "etcd unavailable", new StatusRuntimeException(Status.UNAVAILABLE)));

        var result = service.cancel(STUB);

        assertTrue(result.isFailedWithStatus(LifecycleErrors.LIFECYCLE_PIPELINE_RUNTIME_UNREADABLE.getStatus()));
        verify(pipelineRepo, never()).cancelOrphan(any(), any());
    }

    @Test
    void refusesWhenUpdatedWithinGrace() {
        when(pipelineRepo.find(STUB)).thenReturn(pipe(PipelineStatus.RUNNING, Instant.now().minusSeconds(60)));
        when(pipelineStore.find(STUB)).thenReturn(null);
        when(jobAttemptRepo.list(STUB)).thenReturn(List.of());
        when(stageRepo.listByPipeline(STUB)).thenReturn(List.of());

        var result = service.cancel(STUB);

        assertTrue(result.isFailedWithStatus(LifecycleErrors.LIFECYCLE_PIPELINE_DISALLOWED_BY_GRACE_PERIOD.getStatus()));
        verify(pipelineRepo, never()).cancelOrphan(any(), any());
    }

    @Test
    void cancelsAllLayersAtLastUpdatedTime() {
        var pipeUpdatedAt = Instant.now().minus(GRACE).minusSeconds(600);
        var stageUpdatedAt = Instant.now().minus(GRACE).minusSeconds(300);
        var jobUpdatedAt = Instant.now().minus(GRACE).minusSeconds(60);
        var job = job(JobAttemptStatus.RUNNING, jobUpdatedAt);
        var pipe = pipe(PipelineStatus.RUNNING, pipeUpdatedAt);
        when(pipelineRepo.find(STUB)).thenReturn(pipe);
        when(pipelineRepo.cancelOrphan(STUB, jobUpdatedAt)).thenReturn(1);
        when(pipelineStore.find(STUB)).thenReturn(null);
        when(stageRepo.listByPipeline(STUB)).thenReturn(List.of(stage(stageUpdatedAt)));
        when(jobAttemptRepo.list(STUB)).thenReturn(List.of(job));
        when(jobStore.heartbeat()).thenReturn(aliveHeartbeat(job, false));

        var result = service.cancel(STUB);

        assertTrue(result.isSuccess());
        verify(pipelineRepo).cancelOrphan(STUB, jobUpdatedAt);
        verify(stageRepo).cancelOrphan(STUB, jobUpdatedAt);
        verify(jobAttemptRepo).cancelOrphan(STUB, jobUpdatedAt);
        verify(terminalActivity).publish(pipe, PipelineStatus.CANCELED, jobUpdatedAt);
    }

    @Test
    void ignoresTerminalJobsWhenCheckingHeartbeat() {
        var job = job(JobAttemptStatus.SUCCESS, Instant.now().minus(GRACE).minusSeconds(60));
        when(pipelineRepo.find(STUB)).thenReturn(pipe(PipelineStatus.RUNNING, job.getUpdatedAt()));
        when(pipelineStore.find(STUB)).thenReturn(null);
        when(jobAttemptRepo.list(STUB)).thenReturn(List.of(job));
        when(stageRepo.listByPipeline(STUB)).thenReturn(List.of());

        var result = service.cancel(STUB);

        assertTrue(result.isSuccess());
        verify(jobStore, never()).heartbeat();
    }


    @Test
    void failSkipsTerminalPipeline() {
        when(pipelineRepo.find(STUB)).thenReturn(pipe(PipelineStatus.FAILED, Instant.now()));

        assertFalse(service.fail(STUB));
        verifyNoInteractions(stageRepo, jobAttemptRepo, terminalActivity);
    }

    @Test
    void failSkipsWhenRuntimeStatePresent() {
        when(pipelineRepo.find(STUB)).thenReturn(pipe(PipelineStatus.RUNNING, Instant.now()));
        when(pipelineStore.find(STUB)).thenReturn(mock(PipelineStateRecord.class));

        assertFalse(service.fail(STUB));
        verify(pipelineRepo, never()).failOrphan(any(), any(), any());
    }

    @Test
    void failSkipsWhenRuntimeStateUnreadable() {
        when(pipelineRepo.find(STUB)).thenReturn(pipe(PipelineStatus.RUNNING, Instant.now()));
        when(pipelineStore.find(STUB)).thenThrow(new RuntimeStateUnreadableException(
                "etcd unavailable", new StatusRuntimeException(Status.UNAVAILABLE)));

        assertFalse(service.fail(STUB));
        verify(pipelineRepo, never()).failOrphan(any(), any(), any());
    }

    @Test
    void failTerminatesAllLayers() {
        when(pipelineRepo.find(STUB)).thenReturn(pipe(PipelineStatus.RUNNING, Instant.now()));
        when(pipelineStore.find(STUB)).thenReturn(null);
        var updated = pipe(PipelineStatus.FAILED, Instant.now());
        updated.setFailureReason("runtime_state_lost");
        when(pipelineRepo.require(STUB)).thenReturn(updated);
        when(pipelineRepo.failOrphan(eq(STUB), eq(updated.getFailureReason()), any())).thenReturn(1);

        assertTrue(service.fail(STUB));

        verify(pipelineRepo).failOrphan(eq(STUB), eq(updated.getFailureReason()), any());
        verify(stageRepo).failOrphan(eq(STUB), any());
        verify(jobAttemptRepo).failOrphan(eq(STUB), any());
        verify(terminalActivity).publish(eq(updated), eq(PipelineStatus.FAILED), any());
    }

    @Test
    void cancelSkipsCascadeWhenConvergedConcurrently() {
        var jobUpdatedAt = Instant.now().minus(GRACE).minusSeconds(60);
        when(pipelineRepo.find(STUB)).thenReturn(pipe(PipelineStatus.RUNNING, jobUpdatedAt));
        when(pipelineStore.find(STUB)).thenReturn(null);
        when(jobAttemptRepo.list(STUB)).thenReturn(List.of());
        when(stageRepo.listByPipeline(STUB)).thenReturn(List.of());
        when(pipelineRepo.cancelOrphan(STUB, jobUpdatedAt)).thenReturn(0);

        var result = service.cancel(STUB);

        assertTrue(result.isSuccess());
        verify(stageRepo, never()).cancelOrphan(any(), any());
        verify(jobAttemptRepo, never()).cancelOrphan(any(), any());
        verifyNoInteractions(terminalActivity);
    }

    @Test
    void probesRuntimeStateOutsideTransaction() {
        when(pipelineRepo.find(STUB)).thenReturn(pipe(PipelineStatus.RUNNING, Instant.now().minus(GRACE)));
        when(pipelineStore.find(STUB)).thenReturn(null);
        when(jobAttemptRepo.list(STUB)).thenReturn(List.of());
        when(stageRepo.listByPipeline(STUB)).thenReturn(List.of());
        when(pipelineRepo.cancelOrphan(eq(STUB), any())).thenReturn(1);

        service.cancel(STUB);

        var order = inOrder(txManager, pipelineStore);
        order.verify(pipelineStore).find(STUB);
        order.verify(txManager).getTransaction(any());
    }

    private static PipelinePO pipe(PipelineStatus status, Instant updatedAt) {
        var po = new PipelinePO();
        po.setId(100L);
        po.setIid(3);
        po.setPlanId(9L);
        po.setProjectId(1L);
        po.setStatus(status);
        po.setUpdatedAt(updatedAt);
        po.setCreatedAt(updatedAt);
        return po;
    }

    private static StagePO stage(Instant updatedAt) {
        var po = new StagePO();
        po.setUpdatedAt(updatedAt);
        return po;
    }

    private static JobAttemptPO job(JobAttemptStatus status, Instant updatedAt) {
        var po = new JobAttemptPO();
        po.setPipelineId(PIPELINE_ID);
        po.setStageIid(STAGE_IID);
        po.setJobIid(JOB_IID);
        po.setLatest(true);
        po.setStatus(status);
        po.setUpdatedAt(updatedAt);
        return po;
    }

    private static HeartbeatLease<JobStub> aliveHeartbeat(JobAttemptPO job, boolean alive) {
        var lease = mockLease(JobStub.class);
        if (alive) {
            when(lease.isAlive(JobStub.of(job))).thenReturn(true);
        }
        return lease;
    }

}
