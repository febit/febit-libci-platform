/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.lifecycle;

import org.febit.lang.protocol.IResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.tabletest.junit.TableTest;

import org.febit.libci.platform.common.domain.job.JobAttemptStatus;
import org.febit.libci.platform.common.domain.job.RunWhen;
import org.febit.libci.platform.common.domain.stage.StageStatus;
import org.febit.libci.platform.common.domain.stub.JobStub;
import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.common.domain.stub.StageStub;
import org.febit.libci.platform.common.domain.workflow.StageFate;
import org.febit.libci.platform.workflow.contract.state.JobState;
import org.febit.libci.platform.workflow.contract.state.StageState;
import org.febit.libci.platform.workflow.model.state.JobStateRecord;
import org.febit.libci.platform.workflow.model.state.StageStateRecord;
import org.febit.libci.platform.workflow.store.JobStore;
import org.febit.libci.platform.workflow.store.StageStore;

import java.time.Instant;
import java.util.List;
import java.util.OptionalLong;
import java.util.function.Function;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class StageLifecycleTest {

    private final PipelineStub pipe = PipelineStub.of(1L);
    @Mock
    private StageStore store;
    @Mock
    private JobStore jobStore;
    @Mock
    private JobLifecycle jobLifecycle;
    @Mock
    private LifecycleAdvanceHelper advanceHelper;
    @InjectMocks
    private StageLifecycle service;

    private static StageStub stageStub(int iid) {
        return StageStub.of(PipelineStub.of(1L), iid);
    }

    private static StageStateRecord stage(StageStub stub, StageStatus status, StageFate fate) {
        return new StageStateRecord(
                stub,
                StageState.builder().status(status).fate(fate).initiatedAt(Instant.EPOCH).build(),
                5L);
    }

    private static JobStateRecord job(JobAttemptStatus status) {
        return new JobStateRecord(
                JobStub.of(1L, 1, 1),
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
        when(store.find(any())).thenReturn(null);
        when(store.cas(any(), any(), anyLong())).thenReturn(OptionalLong.of(1L));
        when(store.casBatch(any())).thenReturn(OptionalLong.of(1L));
        when(jobStore.listIn(any(StageStub.class))).thenReturn(List.of(job(JobAttemptStatus.SUCCESS)));
        when(jobLifecycle.cancelByStage(any(), any())).thenReturn(IResponse.ok());
        when(jobLifecycle.dispatchInStage(any(), any(), any())).thenReturn(true);
    }

    @Test
    void advance_notFound_returnsStageNotFound() {
        when(store.find(any())).thenReturn(null);
        assertTrue(service.advance(stageStub(1)).isFailed());
    }

    @Test
    void advance_terminalStatuses_returnOk() {
        for (var status : new StageStatus[]{
                StageStatus.SUCCESS, StageStatus.FAILED, StageStatus.CANCELED, StageStatus.SKIPPED}) {
            when(store.find(any())).thenReturn(stage(stageStub(1), status, StageFate.FINE));
            assertTrue(service.advance(stageStub(1)).isSuccess());
        }
    }

    @Test
    void advance_waiting_firstStage_starts() {
        when(store.find(any())).thenReturn(stage(stageStub(1), StageStatus.WAITING, StageFate.FINE));
        assertTrue(service.advance(stageStub(1)).isSuccess());
        verify(store).cas(any(), any(), anyLong());
    }

    @Test
    void advance_waiting_firstStage_casFailed() {
        when(store.find(any())).thenReturn(stage(stageStub(1), StageStatus.WAITING, StageFate.FINE));
        when(store.cas(any(), any(), anyLong())).thenReturn(OptionalLong.empty());
        assertTrue(service.advance(stageStub(1)).isFailed());
    }

    @Test
    void advance_waiting_prevNotFound_returnsError() {
        when(store.find(any())).thenAnswer(inv -> {
            var s = (StageStub) inv.getArgument(0);
            return s.stageIid() == 2 ? stage(stageStub(2), StageStatus.WAITING, StageFate.FINE) : null;
        });
        assertTrue(service.advance(stageStub(2)).isFailed());
    }

    @Test
    void advance_waiting_prevBlocking_returnsNotReady() {
        when(store.find(any())).thenAnswer(inv -> {
            var s = (StageStub) inv.getArgument(0);
            return switch (s.stageIid()) {
                case 2 -> stage(stageStub(2), StageStatus.WAITING, StageFate.FINE);
                case 1 -> stage(stageStub(1), StageStatus.RUNNING, StageFate.FINE);
                default -> null;
            };
        });
        assertTrue(service.advance(stageStub(2)).isFailed());
    }

    @Test
    void advance_waiting_prevSuccess_startsInheritedFate() {
        when(store.find(any())).thenAnswer(inv -> {
            var s = (StageStub) inv.getArgument(0);
            return switch (s.stageIid()) {
                case 2 -> stage(stageStub(2), StageStatus.WAITING, StageFate.FINE);
                case 1 -> stage(stageStub(1), StageStatus.SUCCESS, StageFate.FAIL);
                default -> null;
            };
        });
        assertTrue(service.advance(stageStub(2)).isSuccess());
        verify(store).cas(any(), any(), anyLong());
    }

    @TableTest("""
            Scenario            | status
            running completes   | RUNNING
            canceling completes | CANCELING
            """)
    void advance_withAllTerminalJobs_completes(StageStatus status) {
        when(store.find(any())).thenReturn(stage(stageStub(1), status, StageFate.FINE));
        when(jobStore.listIn(any(StageStub.class))).thenReturn(List.of(job(JobAttemptStatus.SUCCESS)));

        assertThat(service.advance(stageStub(1)).isSuccess()).as("status=%s", status).isTrue();
        verify(store).cas(any(), any(), anyLong());
    }

    @Test
    void advance_running_allJobsSkipped_completesAsSkipped() {
        when(store.find(any())).thenReturn(stage(stageStub(1), StageStatus.RUNNING, StageFate.FINE));
        when(jobStore.listIn(any(StageStub.class))).thenReturn(List.of(job(JobAttemptStatus.SKIPPED)));

        var captor = ArgumentCaptor.forClass(StageState.class);
        assertThat(service.advance(stageStub(1)).isSuccess()).isTrue();
        verify(store).cas(any(), captor.capture(), anyLong());
        assertThat(captor.getValue().status()).isEqualTo(StageStatus.SKIPPED);
    }

    @Test
    void advance_canceling_allJobsSkipped_completesAsSkipped() {
        when(store.find(any())).thenReturn(stage(stageStub(1), StageStatus.CANCELING, StageFate.FINE));
        when(jobStore.listIn(any(StageStub.class))).thenReturn(List.of(job(JobAttemptStatus.SKIPPED)));

        var captor = ArgumentCaptor.forClass(StageState.class);
        assertThat(service.advance(stageStub(1)).isSuccess()).isTrue();
        verify(store).cas(any(), captor.capture(), anyLong());
        assertThat(captor.getValue().status()).isEqualTo(StageStatus.SKIPPED);
    }

    @Test
    void advance_running_allTerminal_casFailed() {
        when(store.find(any())).thenReturn(stage(stageStub(1), StageStatus.RUNNING, StageFate.FINE));
        when(jobStore.listIn(any(StageStub.class))).thenReturn(List.of(job(JobAttemptStatus.SUCCESS)));
        when(store.cas(any(), any(), anyLong())).thenReturn(OptionalLong.empty());
        assertTrue(service.advance(stageStub(1)).isFailed());
    }

    @Test
    void advance_running_notAllTerminal_dispatches() {
        when(store.find(any())).thenReturn(stage(stageStub(1), StageStatus.RUNNING, StageFate.FINE));
        when(jobStore.listIn(any(StageStub.class))).thenReturn(List.of(job(JobAttemptStatus.CREATED)));
        assertTrue(service.advance(stageStub(1)).isSuccess());
        verify(store, never()).cas(any(), any(), anyLong());
        verify(jobLifecycle).dispatchInStage(any(), any(), any());
    }

    @Test
    void advance_running_notAllTerminal_dispatchFalse_isOk() {
        when(store.find(any())).thenReturn(stage(stageStub(1), StageStatus.RUNNING, StageFate.FINE));
        when(jobStore.listIn(any(StageStub.class))).thenReturn(List.of(job(JobAttemptStatus.CREATED)));
        when(jobLifecycle.dispatchInStage(any(), any(), any())).thenReturn(false);
        assertTrue(service.advance(stageStub(1)).isSuccess());
    }

    @Test
    void advance_canceling_cancelByStageFailed() {
        when(store.find(any())).thenReturn(stage(stageStub(1), StageStatus.CANCELING, StageFate.FINE));
        when(jobStore.listIn(any(StageStub.class))).thenReturn(List.of(job(JobAttemptStatus.CREATED)));
        when(jobLifecycle.cancelByStage(any(), any())).thenReturn(IResponse.failed(1, "CANCEL_FAILED", "boom"));
        assertTrue(service.advance(stageStub(1)).isFailed());
    }

    @Test
    void advance_canceling_cancelByStageOk() {
        when(store.find(any())).thenReturn(stage(stageStub(1), StageStatus.CANCELING, StageFate.FINE));
        when(jobStore.listIn(any(StageStub.class))).thenReturn(List.of(job(JobAttemptStatus.CREATED)));
        assertTrue(service.advance(stageStub(1)).isSuccess());
    }

    @Test
    void resetForRetry_emptyStages_ok() {
        when(store.listIn(any(PipelineStub.class))).thenReturn(List.of());
        assertTrue(service.resetForRetry(pipe, 1).isSuccess());
        verify(store, never()).casBatch(any());
    }

    @Test
    void resetForRetry_allBelowFromIid_ok() {
        when(store.listIn(any(PipelineStub.class))).thenReturn(List.of(
                stage(stageStub(1), StageStatus.WAITING, StageFate.FINE),
                stage(stageStub(2), StageStatus.WAITING, StageFate.FINE)));
        assertTrue(service.resetForRetry(pipe, 3).isSuccess());
        verify(store, never()).casBatch(any());
    }

    @Test
    void resetForRetry_casFailed() {
        when(store.listIn(any(PipelineStub.class))).thenReturn(List.of(
                stage(stageStub(2), StageStatus.WAITING, StageFate.FINE)));
        when(store.casBatch(any())).thenReturn(OptionalLong.empty());
        assertTrue(service.resetForRetry(pipe, 1).isFailed());
    }

    @Test
    void resetForRetry_success() {
        when(jobStore.listIn(any(StageStub.class))).thenReturn(List.of(job(JobAttemptStatus.FAILED)));
        when(store.listIn(any(PipelineStub.class))).thenReturn(List.of(
                stage(stageStub(2), StageStatus.RUNNING, StageFate.FINE)));
        assertTrue(service.resetForRetry(pipe, 1).isSuccess());

        var captor = ArgumentCaptor.<List<StageStateRecord>>captor();
        verify(store).casBatch(captor.capture());
        assertThat(captor.getValue()).hasSize(1);
        var reset = captor.getValue().getFirst();
        assertEquals(StageStatus.WAITING, reset.value().status());
        assertEquals(StageFate.FAIL, reset.value().fate());
    }
}
