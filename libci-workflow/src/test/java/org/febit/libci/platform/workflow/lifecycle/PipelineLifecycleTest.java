/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.lifecycle;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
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
import org.febit.libci.platform.workflow.contract.state.JobState;
import org.febit.libci.platform.workflow.contract.state.PipelineState;
import org.febit.libci.platform.workflow.contract.state.StageState;
import org.febit.libci.platform.workflow.contract.store.Change;
import org.febit.libci.platform.workflow.contract.store.LifecycleStore;
import org.febit.libci.platform.workflow.model.state.JobStateRecord;
import org.febit.libci.platform.workflow.model.state.PipelineStateRecord;
import org.febit.libci.platform.workflow.model.state.StageStateRecord;
import org.febit.libci.platform.workflow.support.LifecycleMetrics;
import org.febit.libci.platform.workflow.support.StateTransitionsImpl;

import java.time.Instant;
import java.util.List;
import java.util.OptionalLong;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.atLeast;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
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
    private RetryExecutor retryExecutor;
    @Mock
    private LifecycleStore<PipelineState, StageState, JobState> store;
    private PipelineLifecycle<PipelineState, StageState, JobState> service;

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

    private void stubStagesForAdvance() {
        when(store.find(any(StageStub.class))).thenAnswer(inv -> {
            var s = (StageStub) inv.getArgument(0);
            return switch (s.stageIid()) {
                case 1 -> stage(stageStub(1), StageStatus.SUCCESS, StageFate.FINE);
                case 2 -> stage(stageStub(2), StageStatus.WAITING, StageFate.FINE);
                default -> null;
            };
        });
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
        service = LifecycleFactory.<PipelineState, StageState, JobState>create()
                .store(store)
                .transitions(new StateTransitionsImpl(actor))
                .retryExecutor(retryExecutor)
                .delayScheduler(mock(DelayScheduler.class))
                .build()
                .pipeline();
        when(retryExecutor.withRetry(any(), any())).thenAnswer(
                inv -> ((Function<?, ?>) inv.getArgument(1)).apply(inv.getArgument(0)));

        when(store.find(any(PipelineStub.class))).thenReturn(null);
        when(store.find(any(StageStub.class))).thenReturn(null);
        when(store.find(any(JobStub.class))).thenReturn(null);
        when(store.commit(any(Change[].class))).thenReturn(OptionalLong.of(1L));
        when(store.commit(anyList())).thenReturn(OptionalLong.of(1L));
    }

    @Test
    void start_notCreated_returnsStateConflict() {
        when(store.find(any(PipelineStub.class))).thenReturn(pipe(PipelineStatus.SUCCESS, 1, 1, 5L));

        var result = service.start(pipeStub);

        assertEquals(false, result.isOk());
        assertEquals("LIFECYCLE_PIPELINE_STATE_CONFLICT", result.error().name());
        verify(store, never()).find(any(StageStub.class));
    }

    @Test
    void start_casFailed_returnsCasFailed() {
        when(store.find(any(PipelineStub.class))).thenReturn(pipe(PipelineStatus.CREATED, 1, 1, 5L));
        when(store.commit(any(Change[].class))).thenReturn(OptionalLong.empty());

        var result = service.start(pipeStub);

        assertEquals(false, result.isOk());
        assertEquals("LIFECYCLE_PIPELINE_CAS_FAILED", result.error().name());
        verify(store, never()).find(any(StageStub.class));
    }

    @Test
    void start_success_advancesFirstStage() {
        when(store.find(any(PipelineStub.class))).thenReturn(pipe(PipelineStatus.CREATED, 1, 1, 5L));
        when(store.find(any(StageStub.class))).thenReturn(stage(stageStub(1), StageStatus.WAITING, StageFate.FINE));

        var result = service.start(pipeStub);

        assertTrue(result.isOk());
        verify(store, atLeastOnce()).find(stageStub(1));
    }

    @Test
    void advance_notFound_throws() {
        when(store.find(any(PipelineStub.class))).thenReturn(null);
        assertThrows(RuntimeException.class, () -> service.advance(pipeStub));
    }

    @Test
    void advance_created_returnsStateConflict() {
        when(store.find(any(PipelineStub.class))).thenReturn(pipe(PipelineStatus.CREATED, 1, 3, 5L));
        assertEquals(409, service.advance(pipeStub).toResponse().getStatus());
    }

    @Test
    void advance_terminalStatuses_returnOk() {
        for (var status : new PipelineStatus[]{
                PipelineStatus.SUCCESS, PipelineStatus.FAILED,
                PipelineStatus.CANCELED, PipelineStatus.RETRY_RESETTING}) {
            when(store.find(any(PipelineStub.class))).thenReturn(pipe(status, 1, 3, 5L));
            assertTrue(service.advance(pipeStub).isOk());
        }
    }

    @Test
    void advanceNextStage_prevStageNull_returnsStageNotFound() {
        when(store.find(any(PipelineStub.class))).thenReturn(pipe(PipelineStatus.RUNNING, 1, 3, 5L));
        when(store.find(any(StageStub.class))).thenReturn(null);
        assertTrue(!service.advance(pipeStub).isOk());
    }

    @Test
    void advanceNextStage_prevNotTerminal_advanceOk() {
        when(store.find(any(PipelineStub.class))).thenReturn(pipe(PipelineStatus.RUNNING, 1, 3, 5L));
        when(store.find(any(StageStub.class))).thenReturn(stage(stageStub(1), StageStatus.WAITING, StageFate.FINE));
        assertTrue(service.advance(pipeStub).isOk());
    }

    @Test
    void advanceNextStage_prevNotTerminal_advanceFailed() {
        when(store.find(any(PipelineStub.class))).thenReturn(pipe(PipelineStatus.RUNNING, 1, 3, 5L));
        when(store.find(any(StageStub.class))).thenReturn(stage(stageStub(1), StageStatus.WAITING, StageFate.FINE));
        when(store.commit(any(Change[].class))).thenReturn(OptionalLong.empty());
        assertTrue(!service.advance(pipeStub).isOk());
    }

    @Test
    void advanceNextStage_lastStageComplete_fine() {
        when(store.find(any(PipelineStub.class))).thenReturn(pipe(PipelineStatus.RUNNING, 3, 3, 5L));
        when(store.find(any(StageStub.class))).thenReturn(stage(stageStub(3), StageStatus.SUCCESS, StageFate.FINE));
        assertTrue(service.advance(pipeStub).isOk());
        verify(store, atLeastOnce()).commit(any(Change[].class));
    }

    @Test
    void advanceNextStage_lastStageComplete_failFate() {
        when(store.find(any(PipelineStub.class))).thenReturn(pipe(PipelineStatus.RUNNING, 3, 3, 5L));
        when(store.find(any(StageStub.class))).thenReturn(stage(stageStub(3), StageStatus.SUCCESS, StageFate.FAIL));
        assertTrue(service.advance(pipeStub).isOk());
        verify(store, atLeastOnce()).commit(any(Change[].class));
    }

    @Test
    void advanceNextStage_lastStageComplete_cancelFate() {
        when(store.find(any(PipelineStub.class))).thenReturn(pipe(PipelineStatus.RUNNING, 3, 3, 5L));
        when(store.find(any(StageStub.class))).thenReturn(stage(stageStub(3), StageStatus.SUCCESS, StageFate.CANCEL));
        assertTrue(service.advance(pipeStub).isOk());
        verify(store, atLeastOnce()).commit(any(Change[].class));
    }

    @Test
    void advanceNextStage_lastStageComplete_casFailed() {
        when(store.find(any(PipelineStub.class))).thenReturn(pipe(PipelineStatus.RUNNING, 3, 3, 5L));
        when(store.find(any(StageStub.class))).thenReturn(stage(stageStub(3), StageStatus.SUCCESS, StageFate.FINE));
        when(store.commit(any(Change[].class))).thenReturn(OptionalLong.empty());
        assertTrue(!service.advance(pipeStub).isOk());
    }

    @Test
    void advanceNextStage_nextStageNull_returnsStageNotFound() {
        when(store.find(any(PipelineStub.class))).thenReturn(pipe(PipelineStatus.RUNNING, 1, 3, 5L));
        when(store.find(any(StageStub.class))).thenAnswer(inv -> {
            var s = (StageStub) inv.getArgument(0);
            return s.stageIid() == 1 ? stage(stageStub(1), StageStatus.SUCCESS, StageFate.FINE) : null;
        });
        assertTrue(!service.advance(pipeStub).isOk());
    }

    @Test
    void advanceNextStage_advanceNextStageOk() {
        when(store.find(any(PipelineStub.class))).thenReturn(pipe(PipelineStatus.RUNNING, 1, 3, 5L));
        when(store.find(any(StageStub.class))).thenAnswer(inv -> {
            var s = (StageStub) inv.getArgument(0);
            return switch (s.stageIid()) {
                case 1 -> stage(stageStub(1), StageStatus.SUCCESS, StageFate.FINE);
                case 2 -> stage(stageStub(2), StageStatus.WAITING, StageFate.FINE);
                default -> null;
            };
        });
        assertTrue(service.advance(pipeStub).isOk());
        verify(store, atLeastOnce()).commit(any(Change[].class));
    }

    @Test
    void advanceNextStage_advanceNextStageCasFailed() {
        when(store.find(any(PipelineStub.class))).thenReturn(pipe(PipelineStatus.RUNNING, 1, 3, 5L));
        when(store.find(any(StageStub.class))).thenAnswer(inv -> {
            var s = (StageStub) inv.getArgument(0);
            return switch (s.stageIid()) {
                case 1 -> stage(stageStub(1), StageStatus.SUCCESS, StageFate.FINE);
                case 2 -> stage(stageStub(2), StageStatus.WAITING, StageFate.FINE);
                default -> null;
            };
        });
        when(store.commit(any(Change[].class))).thenReturn(OptionalLong.empty());
        assertTrue(!service.advance(pipeStub).isOk());
    }

    @Test
    void advanceNextStage_advanceNextStageAdvanceFailed() {
        when(store.find(any(PipelineStub.class))).thenReturn(pipe(PipelineStatus.RUNNING, 1, 3, 5L));
        when(store.find(any(StageStub.class))).thenAnswer(inv -> {
            var s = (StageStub) inv.getArgument(0);
            return switch (s.stageIid()) {
                case 1 -> stage(stageStub(1), StageStatus.SUCCESS, StageFate.FINE);
                case 2 -> stage(stageStub(2), StageStatus.WAITING, StageFate.FINE);
                default -> null;
            };
        });
        when(store.commit(any(Change[].class)))
                .thenReturn(OptionalLong.of(1L), OptionalLong.empty());
        assertTrue(!service.advance(pipeStub).isOk());
    }

    @Test
    void cancel_notRunning_returnsDisallowedByState() {
        when(store.find(any(PipelineStub.class))).thenReturn(pipe(PipelineStatus.SUCCESS, 1, 3, 5L));
        assertEquals(422, service.cancel(pipeStub).toResponse().getStatus());
    }

    @Test
    void cancel_alreadyCanceling_isIdempotent() {
        when(store.find(any(PipelineStub.class))).thenReturn(pipe(PipelineStatus.CANCELING, 1, 3, 5L));

        assertTrue(service.cancel(pipeStub).isOk());
        verify(store, never()).commit(any(Change[].class));
    }

    @Test
    void cancel_alreadyCanceled_isIdempotent() {
        when(store.find(any(PipelineStub.class))).thenReturn(pipe(PipelineStatus.CANCELED, 1, 3, 5L));

        assertTrue(service.cancel(pipeStub).isOk());
        verify(store, never()).commit(any(Change[].class));
    }

    @Test
    void cancel_stageNull_returnsStageNotFound() {
        when(store.find(any(PipelineStub.class))).thenReturn(pipe(PipelineStatus.RUNNING, 1, 3, 5L));
        assertTrue(!service.cancel(pipeStub).isOk());
    }

    @Test
    void cancel_stageNotRunning_returnsStateConflict() {
        when(store.find(any(PipelineStub.class))).thenReturn(pipe(PipelineStatus.RUNNING, 1, 3, 5L));
        when(store.find(any(StageStub.class))).thenReturn(stage(stageStub(1), StageStatus.WAITING, StageFate.FINE));
        assertEquals(409, service.cancel(pipeStub).toResponse().getStatus());
    }

    @Test
    void cancel_ok() {
        when(store.find(any(PipelineStub.class))).thenReturn(pipe(PipelineStatus.RUNNING, 1, 3, 5L));
        when(store.find(any(StageStub.class))).thenReturn(stage(stageStub(1), StageStatus.RUNNING, StageFate.FINE));
        assertTrue(service.cancel(pipeStub).isOk());
        verify(store, atLeastOnce()).commit(any(Change[].class));
    }

    @Test
    void cancel_casFailed() {
        when(store.find(any(PipelineStub.class))).thenReturn(pipe(PipelineStatus.RUNNING, 1, 3, 5L));
        when(store.find(any(StageStub.class))).thenReturn(stage(stageStub(1), StageStatus.RUNNING, StageFate.FINE));
        when(store.commit(any(Change[].class))).thenReturn(OptionalLong.empty());
        assertTrue(!service.cancel(pipeStub).isOk());
    }

    @Test
    void advance_terminal_isIdempotent() {
        when(store.find(any(PipelineStub.class))).thenReturn(pipe(PipelineStatus.SUCCESS, 1, 1, 5L));

        var result = service.advance(pipeStub);

        assertTrue(result.isOk());
        assertEquals(PipelineStatus.SUCCESS, result.value().status());
        verify(store, never()).commit(any(Change[].class));
    }

    @Test
    void failStuck_marksFailed() {
        var state = pipe(PipelineStatus.CREATED, 1, 3, 5L);
        when(store.find(state.key())).thenReturn(state);
        when(store.commit(any(Change[].class))).thenReturn(OptionalLong.of(6L));

        var result = service.failStuck(state.key());

        assertTrue(result.isOk());
        verify(store, atLeastOnce()).commit(any(Change[].class));
    }

    @Test
    void failStuck_casFailed() {
        var state = pipe(PipelineStatus.RETRY_RESETTING, 1, 3, 5L);
        when(store.find(state.key())).thenReturn(state);
        when(store.commit(any(Change[].class))).thenReturn(OptionalLong.empty());

        assertTrue(!service.failStuck(state.key()).isOk());
    }

    @Test
    void retry_emptyJobs_returnsJobSelectionRequired() {
        assertEquals(400, service.retry(pipeStub, List.of()).toResponse().getStatus());
    }

    @Test
    void retry_jobNotFound_returnsJobNotFound() {
        when(store.find(any(JobStub.class))).thenReturn(null);
        assertEquals(404, service.retry(pipeStub, List.of(jobStub(2, 1))).toResponse().getStatus());
    }

    @Test
    void retry_jobStatusInvalid_returnsDisallowedByState() {
        when(store.find(any(JobStub.class))).thenReturn(job(jobStub(2, 1), JobAttemptStatus.SUCCESS));
        assertEquals(422, service.retry(pipeStub, List.of(jobStub(2, 1))).toResponse().getStatus());
    }

    @Test
    void retry_pipeStatusNotRetryable_returnsDisallowedByState() {
        when(store.find(any(PipelineStub.class))).thenReturn(pipe(PipelineStatus.SUCCESS, 1, 3, 5L));
        when(store.find(any(JobStub.class))).thenReturn(job(jobStub(2, 1), JobAttemptStatus.FAILED));
        assertEquals(422, service.retry(pipeStub, List.of(jobStub(2, 1))).toResponse().getStatus());
    }

    @Test
    void retry_lockCasFailed_returnsPipelineCasFailed() {
        when(store.find(any(PipelineStub.class))).thenReturn(pipe(PipelineStatus.FAILED, 1, 3, 5L));
        when(store.find(any(JobStub.class))).thenReturn(job(jobStub(2, 1), JobAttemptStatus.FAILED));
        when(store.commit(any(Change[].class))).thenReturn(OptionalLong.empty());
        assertTrue(!service.retry(pipeStub, List.of(jobStub(2, 1))).isOk());
    }

    @Test
    void retry_batchInitialRetryFailed() {
        when(store.find(any(PipelineStub.class))).thenReturn(pipe(PipelineStatus.FAILED, 1, 3, 5L));
        when(store.find(any(JobStub.class))).thenReturn(job(jobStub(2, 1), JobAttemptStatus.FAILED));
        when(store.commit(anyList())).thenReturn(OptionalLong.empty());
        assertTrue(!service.retry(pipeStub, List.of(jobStub(2, 1))).isOk());
    }

    @Test
    void retry_releaseCasFailed() {
        when(store.find(any(PipelineStub.class))).thenReturn(pipe(PipelineStatus.FAILED, 1, 3, 5L));
        when(store.find(any(JobStub.class))).thenReturn(job(jobStub(2, 1), JobAttemptStatus.FAILED));
        when(store.commit(any(Change[].class))).thenReturn(OptionalLong.of(1L), OptionalLong.empty());
        assertTrue(!service.retry(pipeStub, List.of(jobStub(2, 1))).isOk());
    }

    @Test
    void retry_advanceFailed() {
        when(store.find(any(PipelineStub.class))).thenReturn(pipe(PipelineStatus.RUNNING, 1, 3, 5L));
        when(store.find(any(StageStub.class))).thenReturn(null);
        when(store.find(any(JobStub.class))).thenReturn(job(jobStub(2, 1), JobAttemptStatus.FAILED));
        assertTrue(!service.retry(pipeStub, List.of(jobStub(2, 1))).isOk());
    }

    @Test
    void retry_success() {
        when(store.find(any(PipelineStub.class))).thenReturn(pipe(PipelineStatus.FAILED, 1, 3, 5L));
        when(store.find(any(JobStub.class))).thenReturn(job(jobStub(2, 1), JobAttemptStatus.FAILED));
        stubStagesForAdvance();
        assertTrue(service.retry(pipeStub, List.of(jobStub(2, 1))).isOk());
        verify(store, atLeast(2)).commit(any(Change[].class));
        verify(store, atLeast(1)).commit(anyList());
    }

    @Test
    void retry_resetForRetryFailed_loggedNotReturned() {
        when(store.find(any(PipelineStub.class))).thenReturn(pipe(PipelineStatus.FAILED, 1, 3, 5L));
        when(store.find(any(JobStub.class))).thenReturn(job(jobStub(2, 1), JobAttemptStatus.FAILED));
        stubStagesForAdvance();
        when(store.stagesIn(any(PipelineStub.class)))
                .thenReturn(List.of(stage(stageStub(1), StageStatus.RUNNING, StageFate.FINE)));
        when(store.commit(anyList()))
                .thenReturn(OptionalLong.of(1L), OptionalLong.empty());
        assertTrue(service.retry(pipeStub, List.of(jobStub(2, 1))).isOk());
    }

    @Test
    void retry_recoverSkippedFailed_loggedNotReturned() {
        when(store.find(any(PipelineStub.class))).thenReturn(pipe(PipelineStatus.FAILED, 1, 3, 5L));
        when(store.find(any(JobStub.class))).thenReturn(job(jobStub(2, 1), JobAttemptStatus.FAILED));
        stubStagesForAdvance();
        when(store.jobsIn(any(PipelineStub.class)))
                .thenReturn(List.of(job(jobStub(1, 1), JobAttemptStatus.SKIPPED)));
        when(store.commit(anyList()))
                .thenReturn(OptionalLong.of(1L), OptionalLong.empty());
        assertTrue(service.retry(pipeStub, List.of(jobStub(2, 1))).isOk());
    }

}
