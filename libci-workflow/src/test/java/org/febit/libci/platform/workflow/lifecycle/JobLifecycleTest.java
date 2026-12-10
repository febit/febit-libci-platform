/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.lifecycle;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.febit.common.etcd.store.SidePut;
import org.febit.common.rabbit.delay.DelayQueuePublishException;
import org.febit.common.rabbit.delay.RabbitDelayQueue;
import org.febit.lang.protocol.IResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import org.febit.libci.platform.common.domain.job.JobAttemptStatus;
import org.febit.libci.platform.common.domain.job.RunWhen;
import org.febit.libci.platform.common.domain.operation.Actor;
import org.febit.libci.platform.common.domain.stub.JobAttemptStub;
import org.febit.libci.platform.common.domain.stub.JobStub;
import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.common.domain.stub.RunnerStub;
import org.febit.libci.platform.common.domain.stub.StageStub;
import org.febit.libci.platform.common.domain.workflow.StageFate;
import org.febit.libci.platform.workflow.component.LifecycleMetrics;
import org.febit.libci.platform.workflow.contract.model.ClaimedJob;
import org.febit.libci.platform.workflow.contract.model.JobClaimResult;
import org.febit.libci.platform.workflow.contract.model.JobReport;
import org.febit.libci.platform.workflow.contract.state.JobState;
import org.febit.libci.platform.workflow.model.state.JobStateRecord;
import org.febit.libci.platform.workflow.repository.JobAttemptRepo;
import org.febit.libci.platform.workflow.repository.JobPlanRepo;
import org.febit.libci.platform.workflow.store.HeartbeatLease;
import org.febit.libci.platform.workflow.store.JobStore;
import org.febit.libci.platform.workflow.store.RelationStore;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.OptionalLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class JobLifecycleTest {

    @Mock
    private Actor actor;

    @Spy
    private final LifecycleMetrics metrics = new LifecycleMetrics(new SimpleMeterRegistry());
    @Mock
    private JobStore store;
    @Mock
    private RelationStore relationStore;
    @Mock
    private JobPlanRepo planRepo;
    @Mock
    private JobAttemptRepo attemptRepo;
    @Mock
    private RabbitDelayQueue delayQueue;
    @Mock
    private HeartbeatLease<JobStub> heartbeat;

    @InjectMocks
    private JobLifecycle service;

    private static JobStub stub() {
        return JobStub.of(1L, 1, 1);
    }

    private static JobAttemptStub attempt() {
        return JobAttemptStub.of(stub(), 1);
    }

    private static JobStateRecord record(JobAttemptStatus status) {
        return record(status, RunWhen.ON_SUCCESS, null, 1);
    }

    private static JobStateRecord record(
            JobAttemptStatus status, RunWhen when, Duration delay, int stageIid) {
        return new JobStateRecord(
                JobStub.of(1L, stageIid, 1),
                JobState.builder()
                        .jobId(1L).stageIid(stageIid).jobIid(1).attempt(1)
                        .status(status).retryMax(0)
                        .dependencies(List.of()).dependents(List.of())
                        .when(when).initiatedAt(Instant.EPOCH)
                        .delayDuration(delay)
                        .build(),
                5L);
    }

    @BeforeEach
    void setUp() {
        when(store.heartbeat()).thenReturn(heartbeat);
        when(store.cas(any(), any())).thenReturn(OptionalLong.of(1L));
        when(store.casBatch(any(), any(SidePut[].class))).thenReturn(OptionalLong.of(1L));
        when(store.putBatch(any(), any(SidePut[].class))).thenReturn(OptionalLong.of(1L));
    }

    @Test
    void cancel_notFound_throws() {
        when(store.find(any(JobAttemptStub.class))).thenReturn(null);
        assertThatThrownBy(() -> service.cancel(attempt(), "r"))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("not found");
        verify(store, never()).cas(any(), any());
    }

    @Test
    void cancel_notCancelable_returnsDisallowedByState() {
        when(store.find(any(JobAttemptStub.class))).thenReturn(record(JobAttemptStatus.SUCCESS));
        IResponse<Void> resp = service.cancel(attempt(), "r");
        assertEquals(422, resp.getStatus());
        verify(store, never()).cas(any(), any());
    }

    @Test
    void cancel_running_toCanceling_noTryStop() {
        when(store.find(any(JobAttemptStub.class))).thenReturn(record(JobAttemptStatus.RUNNING));
        IResponse<Void> resp = service.cancel(attempt(), "r");
        assertTrue(resp.isSuccess());
        verify(store).cas(any(), any());
        verify(heartbeat, never()).tryStop(any());
    }

    @Test
    void cancel_scheduled_toCanceled_tryStop() {
        when(store.find(any(JobAttemptStub.class))).thenReturn(record(JobAttemptStatus.SCHEDULED));
        IResponse<Void> resp = service.cancel(attempt(), "r");
        assertTrue(resp.isSuccess());
        verify(heartbeat).tryStop(any());
    }

    @Test
    void cancel_casConflict_returnsCasFailed() {
        when(store.find(any(JobAttemptStub.class))).thenReturn(record(JobAttemptStatus.RUNNING));
        when(store.cas(any(), any())).thenReturn(OptionalLong.empty());
        IResponse<Void> resp = service.cancel(attempt(), "r");
        assertFalse(resp.isSuccess());
        verify(heartbeat, never()).tryStop(any());
    }

    @Test
    void confirmManual_notFound_throws() {
        when(store.find(any(JobAttemptStub.class))).thenReturn(null);
        assertThatThrownBy(() -> service.confirmManual(attempt()))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("not found");
    }

    @Test
    void confirmManual_notManual_returnsDisallowedByState() {
        when(store.find(any(JobAttemptStub.class))).thenReturn(record(JobAttemptStatus.SCHEDULED));
        IResponse<Void> resp = service.confirmManual(attempt());
        assertEquals(422, resp.getStatus());
        verify(store, never()).cas(any(), any());
    }

    @Test
    void confirmManual_waitManualConfirm_success() {
        when(store.find(any(JobAttemptStub.class))).thenReturn(record(JobAttemptStatus.MANUAL));
        IResponse<Void> resp = service.confirmManual(attempt());
        assertTrue(resp.isSuccess());
        verify(store).cas(any(), any());
    }

    @Test
    void confirmManual_casConflict_returnsCasFailed() {
        when(store.find(any(JobAttemptStub.class))).thenReturn(record(JobAttemptStatus.MANUAL));
        when(store.cas(any(), any())).thenReturn(OptionalLong.empty());
        IResponse<Void> resp = service.confirmManual(attempt());
        assertFalse(resp.isSuccess());
    }

    @Test
    void complete_terminal_isIdempotent() {
        when(store.find(any(JobAttemptStub.class))).thenReturn(record(JobAttemptStatus.SUCCESS));

        var result = service.complete(JobReport.builder()
                .stub(attempt())
                .status(JobAttemptStatus.SUCCESS)
                .completedAt(Instant.EPOCH)
                .build());

        assertTrue(result.isSuccess());
        verify(store, never()).cas(any(), any(), any(SidePut[].class));
    }

    @Test
    void promoteDelayed_notFound_throws() {
        when(store.find(any(JobAttemptStub.class))).thenReturn(null);
        assertThatThrownBy(() -> service.promoteDelayed(attempt()))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("not found");
    }

    @Test
    void promoteDelayed_notDelayed_returnsStateConflict() {
        when(store.find(any(JobAttemptStub.class))).thenReturn(record(JobAttemptStatus.SCHEDULED));
        IResponse<Void> resp = service.promoteDelayed(attempt());
        assertEquals(409, resp.getStatus());
        verify(store, never()).cas(any(), any());
    }

    @Test
    void promoteDelayed_delayed_success() {
        when(store.find(any(JobAttemptStub.class))).thenReturn(record(JobAttemptStatus.DELAYED));
        IResponse<Void> resp = service.promoteDelayed(attempt());
        assertTrue(resp.isSuccess());
        verify(store).cas(any(), any());
    }

    @Test
    void promoteDelayed_casConflict_returnsCasFailed() {
        when(store.find(any(JobAttemptStub.class))).thenReturn(record(JobAttemptStatus.DELAYED));
        when(store.cas(any(), any())).thenReturn(OptionalLong.empty());
        IResponse<Void> resp = service.promoteDelayed(attempt());
        assertFalse(resp.isSuccess());
    }

    @Test
    void batchInitialRetry_empty_returnsOk() {
        IResponse<List<JobStateRecord>> resp = service.batchInitialRetry(List.of());
        assertTrue(resp.isSuccess());
        verify(store, never()).putBatch(any(), any());
    }

    @Test
    void batchInitialRetry_success_returnsChanged() {
        var jobs = List.of(record(JobAttemptStatus.FAILED), record(JobAttemptStatus.FAILED));
        IResponse<List<JobStateRecord>> resp = service.batchInitialRetry(jobs);
        assertTrue(resp.isSuccess());
        verify(attemptRepo).createForRetry(any());
        verify(store).putBatch(any(), any(SidePut[].class));
    }

    @Test
    void batchInitialRetry_casConflict_returnsCasFailed() {
        var jobs = List.of(record(JobAttemptStatus.FAILED));
        when(store.putBatch(any(), any(SidePut[].class))).thenReturn(OptionalLong.empty());
        IResponse<List<JobStateRecord>> resp = service.batchInitialRetry(jobs);
        assertFalse(resp.isSuccess());
    }

    @Test
    void recoverSkippedForRetry_emptyList() {
        when(store.listIn(any(PipelineStub.class))).thenReturn(List.of());
        IResponse<Void> resp = service.recoverSkippedForRetry(PipelineStub.of(1L), 2);
        assertTrue(resp.isSuccess());
        verify(store, never()).casBatch(any(), any());
    }

    @Test
    void recoverSkippedForRetry_filtersAndRecovers() {
        var skippedEligible = record(JobAttemptStatus.SKIPPED, RunWhen.ON_SUCCESS, null, 2);
        var notSkipped = record(JobAttemptStatus.SUCCESS, RunWhen.ON_SUCCESS, null, 2);
        var skippedBelow = record(JobAttemptStatus.SKIPPED, RunWhen.ON_SUCCESS, null, 1);
        when(store.listIn(any(PipelineStub.class)))
                .thenReturn(List.of(skippedEligible, notSkipped, skippedBelow));

        IResponse<Void> resp = service.recoverSkippedForRetry(PipelineStub.of(1L), 2);

        assertTrue(resp.isSuccess());
        var captor = ArgumentCaptor.<List<JobStateRecord>>captor();
        verify(store).casBatch(captor.capture(), any(SidePut[].class));
        assertThat(captor.getValue()).hasSize(1);
        var recovered = captor.getValue().getFirst().value();
        assertEquals(JobAttemptStatus.CREATED, recovered.status());
        assertEquals(1, recovered.attempt());
        assertNull(recovered.result());
    }

    @Test
    void recoverSkippedForRetry_casConflict_returnsCasFailed() {
        when(store.listIn(any(PipelineStub.class)))
                .thenReturn(List.of(record(JobAttemptStatus.SKIPPED, RunWhen.ON_SUCCESS, null, 2)));
        when(store.casBatch(any(), any(SidePut[].class))).thenReturn(OptionalLong.empty());
        IResponse<Void> resp = service.recoverSkippedForRetry(PipelineStub.of(1L), 2);
        assertFalse(resp.isSuccess());
    }

    @Test
    void claim_notFound() {
        when(store.find(any(JobAttemptStub.class))).thenReturn(null);
        assertSame(JobClaimResult.Rejected.NOT_FOUND, service.claim(attempt(), mock(RunnerStub.class)));
    }

    @Test
    void claim_notScheduled() {
        when(store.find(any(JobAttemptStub.class))).thenReturn(record(JobAttemptStatus.CREATED));
        assertSame(JobClaimResult.Rejected.NOT_SCHEDULED, service.claim(attempt(), mock(RunnerStub.class)));
    }

    @Test
    void claim_success_touchesHeartbeat() {
        when(store.find(any(JobAttemptStub.class))).thenReturn(record(JobAttemptStatus.SCHEDULED));
        var result = service.claim(attempt(), mock(RunnerStub.class));
        assertInstanceOf(ClaimedJob.class, result);
        verify(heartbeat).touch(any());
    }

    @Test
    void claim_casConflict() {
        when(store.find(any(JobAttemptStub.class))).thenReturn(record(JobAttemptStatus.SCHEDULED));
        when(store.cas(any(), any())).thenReturn(OptionalLong.empty());
        assertSame(JobClaimResult.Rejected.CAS_CONFLICT, service.claim(attempt(), mock(RunnerStub.class)));
    }

    @Test
    void dispatchDelayed_armsDelayQueue() {
        var stage = StageStub.of(PipelineStub.of(1L), 1);
        var delayed = record(JobAttemptStatus.CREATED, RunWhen.DELAYED, Duration.ofSeconds(5), 1);

        boolean dispatched = service.dispatchInStage(stage, StageFate.FINE, List.of(delayed));

        assertTrue(dispatched);
        verify(delayQueue).offer(any());
    }

    @Test
    void dispatchDelayed_offerThrows_isCaught() {
        var stage = StageStub.of(PipelineStub.of(1L), 1);
        var delayed = record(JobAttemptStatus.CREATED, RunWhen.DELAYED, Duration.ofSeconds(5), 1);
        doThrow(new DelayQueuePublishException("boom")).when(delayQueue).offer(any());

        boolean dispatched = service.dispatchInStage(stage, StageFate.FINE, List.of(delayed));

        assertTrue(dispatched);
        verify(delayQueue).offer(any());
    }

    @Test
    void dispatchManual_entersManualWait() {
        var stage = StageStub.of(PipelineStub.of(1L), 1);
        var manual = record(JobAttemptStatus.CREATED, RunWhen.MANUAL, null, 1);

        boolean dispatched = service.dispatchInStage(stage, StageFate.FINE, List.of(manual));

        assertTrue(dispatched);
        var transitions = capturedTransitions();
        assertThat(transitions).hasSize(1);
        assertSame(JobAttemptStatus.MANUAL, transitions.getFirst().value().status());
    }

    @Test
    void dispatchManual_afterConfirmation_schedulesDirectly() {
        var stage = StageStub.of(PipelineStub.of(1L), 1);
        var confirmed = new JobStateRecord(
                JobStub.of(1L, 1, 1),
                JobState.builder()
                        .jobId(1L).stageIid(1).jobIid(1).attempt(2)
                        .status(JobAttemptStatus.CREATED).retryMax(1)
                        .dependencies(List.of()).dependents(List.of())
                        .when(RunWhen.MANUAL).initiatedAt(Instant.EPOCH)
                        .manualConfirmedAt(Instant.EPOCH)
                        .build(),
                5L
        );

        boolean dispatched = service.dispatchInStage(stage, StageFate.FINE, List.of(confirmed));

        assertTrue(dispatched);
        var transitions = capturedTransitions();
        assertThat(transitions).hasSize(1);
        assertSame(JobAttemptStatus.SCHEDULED, transitions.getFirst().value().status());
    }

    private List<JobStateRecord> capturedTransitions() {
        var captor = ArgumentCaptor.<List<JobStateRecord>>captor();
        verify(store).casBatch(captor.capture(), any(SidePut[].class));
        return captor.getValue();
    }
}
