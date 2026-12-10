/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.lifecycle;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.febit.common.etcd.store.SidePut;
import org.febit.lang.protocol.IResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import org.febit.libci.platform.common.domain.job.JobAttemptStatus;
import org.febit.libci.platform.common.domain.job.RunWhen;
import org.febit.libci.platform.common.domain.operation.Actor;
import org.febit.libci.platform.common.domain.pipeline.PipelineStatus;
import org.febit.libci.platform.common.domain.stage.StageStatus;
import org.febit.libci.platform.common.domain.stub.JobStub;
import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.common.domain.stub.StageStub;
import org.febit.libci.platform.common.domain.workflow.StageFate;
import org.febit.libci.platform.jmodel.po.PipelinePO;
import org.febit.libci.platform.workflow.component.LifecycleMetrics;
import org.febit.libci.platform.workflow.contract.state.JobState;
import org.febit.libci.platform.workflow.contract.state.PipelineState;
import org.febit.libci.platform.workflow.contract.state.StageState;
import org.febit.libci.platform.workflow.model.state.JobStateRecord;
import org.febit.libci.platform.workflow.model.state.PipelineStateRecord;
import org.febit.libci.platform.workflow.model.state.StageStateRecord;
import org.febit.libci.platform.workflow.repository.PipelineRepo;
import org.febit.libci.platform.workflow.store.JobStore;
import org.febit.libci.platform.workflow.store.PipelineStore;
import org.febit.libci.platform.workflow.store.StageStore;

import java.time.Instant;
import java.util.List;
import java.util.OptionalLong;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class PipelineLifecycleTest {

    @Mock
    private Actor actor;

    @Spy
    private final LifecycleMetrics metrics = new LifecycleMetrics(new SimpleMeterRegistry());
    private final PipelineStub pipeStub = PipelineStub.of(1L);
    @Mock
    private LifecycleAdvanceHelper advanceHelper;
    @Mock
    private PipelineStore store;
    @Mock
    private StageStore stageStore;
    @Mock
    private JobStore jobStore;
    @Mock
    private PipelineRepo repo;
    @Mock
    private JobLifecycle jobLifecycle;
    @Mock
    private StageLifecycle stageLifecycle;
    @InjectMocks
    private PipelineLifecycle service;

    private static StageStub stageStub(int iid) {
        return StageStub.of(PipelineStub.of(1L), iid);
    }

    private static PipelineStateRecord pipe(PipelineStatus status, int stageIid, int stageCount, long rev) {
        return new PipelineStateRecord(
                PipelineStub.of(1L),
                PipelineState.builder()
                        .status(status).stageIid(stageIid).stageCount(stageCount)
                        .initiatedAt(Instant.EPOCH).build(),
                rev);
    }

    private static StageStateRecord stage(StageStub stub, StageStatus status, StageFate fate) {
        return new StageStateRecord(
                stub,
                StageState.builder().status(status).fate(fate).initiatedAt(Instant.EPOCH).build(),
                5L);
    }

    private static JobStub jobStub(int stageIid, int jobIid) {
        return JobStub.of(1L, stageIid, jobIid);
    }

    private static JobStateRecord job(JobStub stub, JobAttemptStatus status) {
        return new JobStateRecord(
                stub,
                JobState.builder()
                        .jobId(1L).stageIid(1).jobIid(1).attempt(1)
                        .status(status).retryMax(0)
                        .dependencies(List.of()).dependents(List.of())
                        .when(RunWhen.ON_SUCCESS).initiatedAt(Instant.EPOCH)
                        .build(),
                5L);
    }

    @BeforeEach
    void setUp() {
        when(advanceHelper.withRetry(any(), any())).thenAnswer(
                inv -> ((Function<?, ?>) inv.getArgument(1)).apply(inv.getArgument(0)));

        when(store.find(any(PipelineStub.class))).thenReturn(null);
        when(store.cas(any(), any(), anyLong())).thenReturn(OptionalLong.of(1L));
        when(store.cas(any(), any(), anyLong(), any(SidePut[].class))).thenReturn(OptionalLong.of(1L));
        when(store.putIfAbsent(any(), any(), any(SidePut[].class))).thenReturn(OptionalLong.of(1L));
        when(stageStore.find(any(StageStub.class))).thenReturn(null);
        when(jobStore.find(any(JobStub.class))).thenReturn(null);

        var po = new PipelinePO();
        po.setStatus(PipelineStatus.CREATED);
        po.setStageCount(2);
        po.setCreatedAt(Instant.EPOCH);
        when(repo.require(any())).thenReturn(po);

        when(stageLifecycle.advanceOnce(any())).thenReturn(IResponse.ok(StageState.ofWaiting()));
        when(stageLifecycle.advance(any())).thenReturn(IResponse.ok());
        when(stageLifecycle.resetForRetry(any(), anyInt())).thenReturn(IResponse.ok());
        when(jobLifecycle.recoverSkippedForRetry(any(), anyInt())).thenReturn(IResponse.ok());
        when(jobLifecycle.batchInitialRetry(any())).thenReturn(IResponse.ok(List.of()));
        when(jobLifecycle.initial(any())).thenReturn(IResponse.ok());
    }

    @Test
    void advance_notFound_throws() {
        when(store.find(any(PipelineStub.class))).thenReturn(null);
        assertThrows(RuntimeException.class, () -> service.advance(pipeStub));
    }

    @Test
    void advance_created_returnsStateConflict() {
        when(store.find(any(PipelineStub.class))).thenReturn(pipe(PipelineStatus.CREATED, 1, 3, 5L));
        assertEquals(409, service.advance(pipeStub).getStatus());
    }

    @Test
    void advance_terminalStatuses_returnOk() {
        for (var status : new PipelineStatus[]{
                PipelineStatus.SUCCESS, PipelineStatus.FAILED,
                PipelineStatus.CANCELED, PipelineStatus.RETRY_RESETTING}) {
            when(store.find(any(PipelineStub.class))).thenReturn(pipe(status, 1, 3, 5L));
            assertTrue(service.advance(pipeStub).isSuccess());
        }
    }

    @Test
    void advanceNextStage_prevStageNull_returnsStageNotFound() {
        when(store.find(any(PipelineStub.class))).thenReturn(pipe(PipelineStatus.RUNNING, 1, 3, 5L));
        when(stageStore.find(any(StageStub.class))).thenReturn(null);
        assertTrue(service.advance(pipeStub).isFailed());
    }

    @Test
    void advanceNextStage_prevNotTerminal_advanceOk() {
        when(store.find(any(PipelineStub.class))).thenReturn(pipe(PipelineStatus.RUNNING, 1, 3, 5L));
        when(stageStore.find(any(StageStub.class))).thenReturn(stage(stageStub(1), StageStatus.WAITING, StageFate.FINE));
        assertTrue(service.advance(pipeStub).isSuccess());
    }

    @Test
    void advanceNextStage_prevNotTerminal_advanceFailed() {
        when(store.find(any(PipelineStub.class))).thenReturn(pipe(PipelineStatus.RUNNING, 1, 3, 5L));
        when(stageStore.find(any(StageStub.class))).thenReturn(stage(stageStub(1), StageStatus.WAITING, StageFate.FINE));
        when(stageLifecycle.advanceOnce(any())).thenReturn(IResponse.failed(1, "STAGE_FAIL", "x"));
        assertTrue(service.advance(pipeStub).isFailed());
    }

    @Test
    void advanceNextStage_lastStageComplete_fine() {
        when(store.find(any(PipelineStub.class))).thenReturn(pipe(PipelineStatus.RUNNING, 3, 3, 5L));
        when(stageStore.find(any(StageStub.class))).thenReturn(stage(stageStub(3), StageStatus.SUCCESS, StageFate.FINE));
        assertTrue(service.advance(pipeStub).isSuccess());
        verify(store).cas(any(), any(), anyLong());
    }

    @Test
    void advanceNextStage_lastStageComplete_failFate() {
        when(store.find(any(PipelineStub.class))).thenReturn(pipe(PipelineStatus.RUNNING, 3, 3, 5L));
        when(stageStore.find(any(StageStub.class))).thenReturn(stage(stageStub(3), StageStatus.SUCCESS, StageFate.FAIL));
        assertFalse(service.advance(pipeStub).isFailed());
        verify(store).cas(any(), any(), anyLong());
    }

    @Test
    void advanceNextStage_lastStageComplete_cancelFate() {
        when(store.find(any(PipelineStub.class))).thenReturn(pipe(PipelineStatus.RUNNING, 3, 3, 5L));
        when(stageStore.find(any(StageStub.class))).thenReturn(stage(stageStub(3), StageStatus.SUCCESS, StageFate.CANCEL));
        assertFalse(service.advance(pipeStub).isFailed());
        verify(store).cas(any(), any(), anyLong());
    }

    @Test
    void advanceNextStage_lastStageComplete_casFailed() {
        when(store.find(any(PipelineStub.class))).thenReturn(pipe(PipelineStatus.RUNNING, 3, 3, 5L));
        when(stageStore.find(any(StageStub.class))).thenReturn(stage(stageStub(3), StageStatus.SUCCESS, StageFate.FINE));
        when(store.cas(any(), any(), anyLong())).thenReturn(OptionalLong.empty());
        assertTrue(service.advance(pipeStub).isFailed());
    }

    @Test
    void advanceNextStage_nextStageNull_returnsStageNotFound() {
        when(store.find(any(PipelineStub.class))).thenReturn(pipe(PipelineStatus.RUNNING, 1, 3, 5L));
        when(stageStore.find(any(StageStub.class))).thenAnswer(inv -> {
            var s = (StageStub) inv.getArgument(0);
            return s.stageIid() == 1 ? stage(stageStub(1), StageStatus.SUCCESS, StageFate.FINE) : null;
        });
        assertTrue(service.advance(pipeStub).isFailed());
    }

    @Test
    void advanceNextStage_advanceNextStageOk() {
        when(store.find(any(PipelineStub.class))).thenReturn(pipe(PipelineStatus.RUNNING, 1, 3, 5L));
        when(stageStore.find(any(StageStub.class))).thenAnswer(inv -> {
            var s = (StageStub) inv.getArgument(0);
            return switch (s.stageIid()) {
                case 1 -> stage(stageStub(1), StageStatus.SUCCESS, StageFate.FINE);
                case 2 -> stage(stageStub(2), StageStatus.WAITING, StageFate.FINE);
                default -> null;
            };
        });
        assertTrue(service.advance(pipeStub).isSuccess());
        verify(store).cas(any(), any(), anyLong());
    }

    @Test
    void advanceNextStage_advanceNextStageCasFailed() {
        when(store.find(any(PipelineStub.class))).thenReturn(pipe(PipelineStatus.RUNNING, 1, 3, 5L));
        when(stageStore.find(any(StageStub.class))).thenAnswer(inv -> {
            var s = (StageStub) inv.getArgument(0);
            return switch (s.stageIid()) {
                case 1 -> stage(stageStub(1), StageStatus.SUCCESS, StageFate.FINE);
                case 2 -> stage(stageStub(2), StageStatus.WAITING, StageFate.FINE);
                default -> null;
            };
        });
        when(store.cas(any(), any(), anyLong())).thenReturn(OptionalLong.empty());
        assertTrue(service.advance(pipeStub).isFailed());
    }

    @Test
    void advanceNextStage_advanceNextStageAdvanceFailed() {
        when(store.find(any(PipelineStub.class))).thenReturn(pipe(PipelineStatus.RUNNING, 1, 3, 5L));
        when(stageStore.find(any(StageStub.class))).thenAnswer(inv -> {
            var s = (StageStub) inv.getArgument(0);
            return switch (s.stageIid()) {
                case 1 -> stage(stageStub(1), StageStatus.SUCCESS, StageFate.FINE);
                case 2 -> stage(stageStub(2), StageStatus.WAITING, StageFate.FINE);
                default -> null;
            };
        });
        when(stageLifecycle.advanceOnce(any())).thenReturn(IResponse.failed(1, "STAGE_FAIL", "x"));
        assertTrue(service.advance(pipeStub).isFailed());
    }

    @Test
    void cancel_notRunning_returnsDisallowedByState() {
        when(store.find(any(PipelineStub.class))).thenReturn(pipe(PipelineStatus.SUCCESS, 1, 3, 5L));
        assertEquals(422, service.cancel(pipeStub).getStatus());
    }

    @Test
    void cancel_alreadyCanceling_isIdempotent() {
        when(store.find(any(PipelineStub.class))).thenReturn(pipe(PipelineStatus.CANCELING, 1, 3, 5L));

        assertTrue(service.cancel(pipeStub).isSuccess());
        verify(store, never()).cas(any(), any(), anyLong(), any(SidePut[].class));
    }

    @Test
    void cancel_alreadyCanceled_isIdempotent() {
        when(store.find(any(PipelineStub.class))).thenReturn(pipe(PipelineStatus.CANCELED, 1, 3, 5L));

        assertTrue(service.cancel(pipeStub).isSuccess());
        verify(store, never()).cas(any(), any(), anyLong(), any(SidePut[].class));
    }

    @Test
    void cancel_stageNull_returnsStageNotFound() {
        when(store.find(any(PipelineStub.class))).thenReturn(pipe(PipelineStatus.RUNNING, 1, 3, 5L));
        when(stageStore.find(any(StageStub.class))).thenReturn(null);
        assertTrue(service.cancel(pipeStub).isFailed());
    }

    @Test
    void cancel_stageNotRunning_returnsStateConflict() {
        when(store.find(any(PipelineStub.class))).thenReturn(pipe(PipelineStatus.RUNNING, 1, 3, 5L));
        when(stageStore.find(any(StageStub.class))).thenReturn(stage(stageStub(1), StageStatus.WAITING, StageFate.FINE));
        assertEquals(409, service.cancel(pipeStub).getStatus());
    }

    @Test
    void cancel_ok() {
        when(store.find(any(PipelineStub.class))).thenReturn(pipe(PipelineStatus.RUNNING, 1, 3, 5L));
        when(stageStore.find(any(StageStub.class))).thenReturn(stage(stageStub(1), StageStatus.RUNNING, StageFate.FINE));
        assertTrue(service.cancel(pipeStub).isSuccess());
        verify(store).cas(any(), any(), anyLong(), any(SidePut[].class));
    }

    @Test
    void cancel_casFailed() {
        when(store.find(any(PipelineStub.class))).thenReturn(pipe(PipelineStatus.RUNNING, 1, 3, 5L));
        when(stageStore.find(any(StageStub.class))).thenReturn(stage(stageStub(1), StageStatus.RUNNING, StageFate.FINE));
        when(store.cas(any(), any(), anyLong(), any(SidePut[].class))).thenReturn(OptionalLong.empty());
        assertTrue(service.cancel(pipeStub).isFailed());
    }

    @Test
    void complete_terminal_isIdempotent() {
        var result = service.complete(
                pipe(PipelineStatus.SUCCESS, 1, 1, 5L),
                stage(stageStub(1), StageStatus.SUCCESS, StageFate.FINE)
        );

        assertTrue(result.isSuccess());
        assertEquals(PipelineStatus.SUCCESS, result.getData().status());
        verify(store, never()).cas(any(), any(), anyLong());
    }

    @Test
    void failStuck_marksFailed() {
        var state = pipe(PipelineStatus.CREATED, 1, 3, 5L);
        when(store.cas(any(), any(), anyLong())).thenReturn(OptionalLong.of(6L));

        var result = service.failStuck(state);

        assertTrue(result.isSuccess());
        assertEquals(PipelineStatus.FAILED, result.getData().status());
        verify(store).cas(any(), any(), anyLong());
    }

    @Test
    void failStuck_casFailed() {
        var state = pipe(PipelineStatus.RETRY_RESETTING, 1, 3, 5L);
        when(store.cas(any(), any(), anyLong())).thenReturn(OptionalLong.empty());

        assertTrue(service.failStuck(state).isFailed());
    }

    @Test
    void retry_emptyJobs_returnsJobSelectionRequired() {
        assertEquals(400, service.retry(pipeStub, List.of()).getStatus());
    }

    @Test
    void retry_jobNotFound_returnsJobNotFound() {
        when(jobStore.find(any(JobStub.class))).thenReturn(null);
        assertEquals(404, service.retry(pipeStub, List.of(jobStub(2, 1))).getStatus());
    }

    @Test
    void retry_jobStatusInvalid_returnsDisallowedByState() {
        when(jobStore.find(any(JobStub.class))).thenReturn(job(jobStub(2, 1), JobAttemptStatus.SUCCESS));
        assertEquals(422, service.retry(pipeStub, List.of(jobStub(2, 1))).getStatus());
    }

    @Test
    void retry_pipeStatusNotRetryable_returnsDisallowedByState() {
        when(store.find(any(PipelineStub.class))).thenReturn(pipe(PipelineStatus.SUCCESS, 1, 3, 5L));
        when(jobStore.find(any(JobStub.class))).thenReturn(job(jobStub(2, 1), JobAttemptStatus.FAILED));
        assertEquals(422, service.retry(pipeStub, List.of(jobStub(2, 1))).getStatus());
    }

    @Test
    void retry_lockCasFailed_returnsPipelineCasFailed() {
        when(store.find(any(PipelineStub.class))).thenReturn(pipe(PipelineStatus.FAILED, 1, 3, 5L));
        when(jobStore.find(any(JobStub.class))).thenReturn(job(jobStub(2, 1), JobAttemptStatus.FAILED));
        when(store.cas(any(), any(), anyLong())).thenReturn(OptionalLong.empty());
        assertTrue(service.retry(pipeStub, List.of(jobStub(2, 1))).isFailed());
    }

    @Test
    void retry_batchInitialRetryFailed() {
        when(store.find(any(PipelineStub.class))).thenReturn(pipe(PipelineStatus.FAILED, 1, 3, 5L));
        when(jobStore.find(any(JobStub.class))).thenReturn(job(jobStub(2, 1), JobAttemptStatus.FAILED));
        when(jobLifecycle.batchInitialRetry(any())).thenReturn(IResponse.failed(1, "BATCH_FAIL", "x"));
        assertTrue(service.retry(pipeStub, List.of(jobStub(2, 1))).isFailed());
    }

    @Test
    void retry_releaseCasFailed() {
        when(store.find(any(PipelineStub.class))).thenReturn(pipe(PipelineStatus.FAILED, 1, 3, 5L));
        when(jobStore.find(any(JobStub.class))).thenReturn(job(jobStub(2, 1), JobAttemptStatus.FAILED));
        when(store.cas(any(), any(), anyLong())).thenReturn(OptionalLong.of(1L), OptionalLong.empty());
        assertTrue(service.retry(pipeStub, List.of(jobStub(2, 1))).isFailed());
    }

    @Test
    void retry_advanceFailed() {
        when(store.find(any(PipelineStub.class))).thenReturn(pipe(PipelineStatus.RUNNING, 1, 3, 5L));
        when(stageStore.find(any(StageStub.class))).thenReturn(null);
        when(jobStore.find(any(JobStub.class))).thenReturn(job(jobStub(2, 1), JobAttemptStatus.FAILED));
        assertTrue(service.retry(pipeStub, List.of(jobStub(2, 1))).isFailed());
    }

    @Test
    void retry_success() {
        when(store.find(any(PipelineStub.class))).thenReturn(pipe(PipelineStatus.FAILED, 1, 3, 5L));
        when(jobStore.find(any(JobStub.class))).thenReturn(job(jobStub(2, 1), JobAttemptStatus.FAILED));
        assertTrue(service.retry(pipeStub, List.of(jobStub(2, 1))).isSuccess());
        verify(stageLifecycle).resetForRetry(any(), anyInt());
        verify(jobLifecycle).recoverSkippedForRetry(any(), anyInt());
    }

    @Test
    void retry_resetForRetryFailed_loggedNotReturned() {
        when(store.find(any(PipelineStub.class))).thenReturn(pipe(PipelineStatus.FAILED, 1, 3, 5L));
        when(jobStore.find(any(JobStub.class))).thenReturn(job(jobStub(2, 1), JobAttemptStatus.FAILED));
        when(stageLifecycle.resetForRetry(any(), anyInt())).thenReturn(IResponse.failed(1, "RESET_FAIL", "x"));
        assertTrue(service.retry(pipeStub, List.of(jobStub(2, 1))).isSuccess());
    }

    @Test
    void retry_recoverSkippedFailed_loggedNotReturned() {
        when(store.find(any(PipelineStub.class))).thenReturn(pipe(PipelineStatus.FAILED, 1, 3, 5L));
        when(jobStore.find(any(JobStub.class))).thenReturn(job(jobStub(2, 1), JobAttemptStatus.FAILED));
        when(jobLifecycle.recoverSkippedForRetry(any(), anyInt())).thenReturn(IResponse.failed(1, "RECOVER_FAIL", "x"));
        assertTrue(service.retry(pipeStub, List.of(jobStub(2, 1))).isSuccess());
    }

    @Test
    void trigger_success() {
        when(store.find(any(PipelineStub.class))).thenReturn(pipe(PipelineStatus.CREATED, 1, 2, 5L));
        assertTrue(service.trigger(pipeStub).isSuccess());
    }

    @Test
    void trigger_poStatusNotCreated_returnsStateConflict() {
        var po = new PipelinePO();
        po.setStatus(PipelineStatus.SUCCESS);
        when(repo.require(any())).thenReturn(po);
        assertEquals(409, service.trigger(pipeStub).getStatus());
    }

    @Test
    void trigger_putIfAbsentFailed_returnsAlreadyInitialized() {
        when(store.putIfAbsent(any(), any(), any(SidePut[].class))).thenReturn(OptionalLong.empty());
        var result = service.trigger(pipeStub);
        assertEquals(422, result.getStatus());
        assertEquals("LIFECYCLE_PIPELINE_ALREADY_INITIALIZED", result.getCode());
    }

    @Test
    void trigger_jobInitFailed() {
        when(jobLifecycle.initial(any())).thenReturn(IResponse.failed(1, "JOB_INIT_FAIL", "x"));
        assertTrue(service.trigger(pipeStub).isFailed());
    }

    @Test
    void trigger_startNotCreated_returnsStateConflict() {
        when(store.find(any(PipelineStub.class))).thenReturn(pipe(PipelineStatus.SUCCESS, 1, 3, 5L));
        assertEquals(409, service.trigger(pipeStub).getStatus());
    }

    @Test
    void trigger_startCasFailed() {
        when(store.find(any(PipelineStub.class))).thenReturn(pipe(PipelineStatus.CREATED, 1, 3, 5L));
        when(store.cas(any(), any(), anyLong())).thenReturn(OptionalLong.empty());
        assertTrue(service.trigger(pipeStub).isFailed());
    }

    @Test
    void trigger_startAdvanceFailed() {
        when(store.find(any(PipelineStub.class))).thenReturn(pipe(PipelineStatus.CREATED, 1, 3, 5L));
        when(stageLifecycle.advance(any())).thenReturn(IResponse.failed(1, "ADV_FAIL", "x"));
        assertTrue(service.trigger(pipeStub).isFailed());
    }
}
