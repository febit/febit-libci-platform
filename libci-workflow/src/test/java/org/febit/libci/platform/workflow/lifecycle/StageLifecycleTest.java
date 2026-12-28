/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.lifecycle;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.tabletest.junit.TableTest;

import org.febit.libci.platform.common.domain.job.JobAttemptStatus;
import org.febit.libci.platform.common.domain.job.RunWhen;
import org.febit.libci.platform.common.domain.operation.Actor;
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
import org.febit.libci.platform.workflow.model.state.StageStateRecord;
import org.febit.libci.platform.workflow.support.StateTransitionsImpl;

import java.time.Instant;
import java.util.List;
import java.util.OptionalLong;
import java.util.function.Function;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class StageLifecycleTest {

    private final PipelineStub pipe = PipelineStub.of(1L);
    @Mock
    private LifecycleStore<PipelineState, StageState, JobState> store;
    @Mock
    private DelayScheduler delayScheduler;
    @Mock
    private RetryExecutor retryExecutor;
    private StageLifecycle<PipelineState, StageState, JobState> service;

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
        var transitions = new StateTransitionsImpl(mock(Actor.class));
        service = new StageLifecycle<>(store,
                new JobLifecycleImpl<>(store, transitions, delayScheduler), transitions, retryExecutor);
        when(retryExecutor.withRetry(any(), any())).thenAnswer(
                inv -> ((Function<?, ?>) inv.getArgument(1)).apply(inv.getArgument(0)));
        when(store.find(any(StageStub.class))).thenReturn(null);
        when(store.find(any(PipelineStub.class))).thenReturn(null);
        when(store.commit(any(Change[].class))).thenReturn(OptionalLong.of(1L));
        when(store.commit(anyList())).thenReturn(OptionalLong.of(1L));
        when(store.jobsIn(any(StageStub.class))).thenReturn(List.of(job(JobAttemptStatus.SUCCESS)));
        when(store.relationChanges(any(JobStub.class), any(JobState.class))).thenReturn(List.of());
    }

    @Test
    void advance_notFound_returnsStageNotFound() {
        when(store.find(any(StageStub.class))).thenReturn(null);
        assertThat(service.advance(stageStub(1)).isOk()).isFalse();
    }

    @Test
    void advance_terminalStatuses_returnOk() {
        for (var status : new StageStatus[]{
                StageStatus.SUCCESS, StageStatus.FAILED, StageStatus.CANCELED, StageStatus.SKIPPED}) {
            when(store.find(any(StageStub.class))).thenReturn(stage(stageStub(1), status, StageFate.FINE));
            assertThat(service.advance(stageStub(1)).isOk()).isTrue();
        }
    }

    @Test
    void advance_waiting_firstStage_starts() {
        when(store.find(any(StageStub.class))).thenReturn(stage(stageStub(1), StageStatus.WAITING, StageFate.FINE));
        assertThat(service.advance(stageStub(1)).isOk()).isTrue();
        verify(store).commit(any(Change[].class));
    }

    @Test
    void advance_waiting_firstStage_casFailed() {
        when(store.find(any(StageStub.class))).thenReturn(stage(stageStub(1), StageStatus.WAITING, StageFate.FINE));
        when(store.commit(any(Change[].class))).thenReturn(OptionalLong.empty());
        when(store.commit(anyList())).thenReturn(OptionalLong.empty());
        assertThat(service.advance(stageStub(1)).isOk()).isFalse();
    }

    @Test
    void advance_waiting_prevNotFound_returnsError() {
        when(store.find(any(StageStub.class))).thenAnswer(inv -> {
            var s = (StageStub) inv.getArgument(0);
            return s.stageIid() == 2 ? stage(stageStub(2), StageStatus.WAITING, StageFate.FINE) : null;
        });
        assertThat(service.advance(stageStub(2)).isOk()).isFalse();
    }

    @Test
    void advance_waiting_prevBlocking_returnsNotReady() {
        when(store.find(any(StageStub.class))).thenAnswer(inv -> {
            var s = (StageStub) inv.getArgument(0);
            return switch (s.stageIid()) {
                case 2 -> stage(stageStub(2), StageStatus.WAITING, StageFate.FINE);
                case 1 -> stage(stageStub(1), StageStatus.RUNNING, StageFate.FINE);
                default -> null;
            };
        });
        assertThat(service.advance(stageStub(2)).isOk()).isFalse();
    }

    @Test
    void advance_waiting_prevSuccess_startsInheritedFate() {
        when(store.find(any(StageStub.class))).thenAnswer(inv -> {
            var s = (StageStub) inv.getArgument(0);
            return switch (s.stageIid()) {
                case 2 -> stage(stageStub(2), StageStatus.WAITING, StageFate.FINE);
                case 1 -> stage(stageStub(1), StageStatus.SUCCESS, StageFate.FAIL);
                default -> null;
            };
        });
        assertThat(service.advance(stageStub(2)).isOk()).isTrue();
        verify(store).commit(any(Change[].class));
    }

    @TableTest("""
            Scenario            | status
            running completes   | RUNNING
            canceling completes | CANCELING
            """)
    void advance_withAllTerminalJobs_completes(StageStatus status) {
        when(store.find(any(StageStub.class))).thenReturn(stage(stageStub(1), status, StageFate.FINE));
        when(store.jobsIn(any(StageStub.class))).thenReturn(List.of(job(JobAttemptStatus.SUCCESS)));

        assertThat(service.advance(stageStub(1)).isOk()).as("status=%s", status).isTrue();
        verify(store).commit(any(Change[].class));
    }

    @Test
    void advance_running_allJobsSkipped_completesAsSkipped() {
        when(store.find(any(StageStub.class))).thenReturn(stage(stageStub(1), StageStatus.RUNNING, StageFate.FINE));
        when(store.jobsIn(any(StageStub.class))).thenReturn(List.of(job(JobAttemptStatus.SKIPPED)));

        var captor = ArgumentCaptor.forClass(Change[].class);
        assertThat(service.advance(stageStub(1)).isOk()).isTrue();
        verify(store).commit(captor.capture());
        assertThat(((StageState) captor.getValue()[0].value()).status()).isEqualTo(StageStatus.SKIPPED);
    }

    @Test
    void advance_canceling_allJobsSkipped_completesAsSkipped() {
        when(store.find(any(StageStub.class))).thenReturn(stage(stageStub(1), StageStatus.CANCELING, StageFate.FINE));
        when(store.jobsIn(any(StageStub.class))).thenReturn(List.of(job(JobAttemptStatus.SKIPPED)));

        var captor = ArgumentCaptor.forClass(Change[].class);
        assertThat(service.advance(stageStub(1)).isOk()).isTrue();
        verify(store).commit(captor.capture());
        assertThat(((StageState) captor.getValue()[0].value()).status()).isEqualTo(StageStatus.SKIPPED);
    }

    @Test
    void advance_running_heavierFateIsMergedByStateMachine() {
        when(store.find(any(StageStub.class))).thenReturn(stage(stageStub(1), StageStatus.RUNNING, StageFate.FINE));
        when(store.jobsIn(any(StageStub.class))).thenReturn(List.of(
                job(JobAttemptStatus.FAILED), job(JobAttemptStatus.RUNNING)));

        var captor = ArgumentCaptor.forClass(Change[].class);
        assertThat(service.advance(stageStub(1)).isOk()).isTrue();
        verify(store).commit(captor.capture());
        assertThat(((StageState) captor.getValue()[0].value()).fate()).isEqualTo(StageFate.FAIL);
    }

    @Test
    void advance_running_sameFateSkipsCas() {
        when(store.find(any(StageStub.class))).thenReturn(stage(stageStub(1), StageStatus.RUNNING, StageFate.FAIL));
        when(store.jobsIn(any(StageStub.class))).thenReturn(List.of(
                job(JobAttemptStatus.FAILED), job(JobAttemptStatus.RUNNING)));

        assertThat(service.advance(stageStub(1)).isOk()).isTrue();
        verify(store, never()).commit(any(Change[].class));
    }

    @Test
    void advance_running_allTerminal_casFailed() {
        when(store.find(any(StageStub.class))).thenReturn(stage(stageStub(1), StageStatus.RUNNING, StageFate.FINE));
        when(store.jobsIn(any(StageStub.class))).thenReturn(List.of(job(JobAttemptStatus.SUCCESS)));
        when(store.commit(any(Change[].class))).thenReturn(OptionalLong.empty());
        when(store.commit(anyList())).thenReturn(OptionalLong.empty());
        assertThat(service.advance(stageStub(1)).isOk()).isFalse();
    }

    @Test
    void advance_running_notAllTerminal_dispatches() {
        when(store.find(any(StageStub.class))).thenReturn(stage(stageStub(1), StageStatus.RUNNING, StageFate.FINE));
        when(store.jobsIn(any(StageStub.class))).thenReturn(List.of(job(JobAttemptStatus.CREATED)));
        assertThat(service.advance(stageStub(1)).isOk()).isTrue();
        verify(store, never()).commit(any(Change[].class));
        verify(store, atLeastOnce()).commit(anyList());
    }

    @Test
    void advance_canceling_cancelByStageFailed() {
        when(store.find(any(StageStub.class))).thenReturn(stage(stageStub(1), StageStatus.CANCELING, StageFate.FINE));
        when(store.jobsIn(any(StageStub.class))).thenReturn(List.of(job(JobAttemptStatus.CREATED)));
        when(store.commit(anyList())).thenReturn(OptionalLong.empty());
        assertThat(service.advance(stageStub(1)).isOk()).isFalse();
    }

    @Test
    void advance_canceling_cancelByStageOk() {
        when(store.find(any(StageStub.class))).thenReturn(stage(stageStub(1), StageStatus.CANCELING, StageFate.FINE));
        when(store.jobsIn(any(StageStub.class))).thenReturn(List.of(job(JobAttemptStatus.CREATED)));
        assertThat(service.advance(stageStub(1)).isOk()).isTrue();
    }

    @Test
    void prepareCancel_running_buildsChange() {
        when(store.find(any(StageStub.class))).thenReturn(stage(stageStub(1), StageStatus.RUNNING, StageFate.FINE));

        var result = service.prepareCancel(stageStub(1));

        assertThat(result.isOk()).isTrue();
        assertThat(result.value().prev().status()).isEqualTo(StageStatus.RUNNING);
        assertThat(result.value().next().status()).isEqualTo(StageStatus.CANCELING);
        assertThat(result.value().side())
                .isEqualTo(Change.cas(stageStub(1), result.value().next(), 5L));
    }

    @Test
    void prepareCancel_nonRunning_returnsConflict() {
        when(store.find(any(StageStub.class))).thenReturn(stage(stageStub(1), StageStatus.SUCCESS, StageFate.FINE));

        assertThat(service.prepareCancel(stageStub(1)).isOk()).isFalse();
    }

    @Test
    void prepareCancel_missing_returnsNotFound() {
        when(store.find(any(StageStub.class))).thenReturn(null);

        assertThat(service.prepareCancel(stageStub(1)).isOk()).isFalse();
    }

    @Test
    void resetForRetry_emptyStages_ok() {
        when(store.stagesIn(any(PipelineStub.class))).thenReturn(List.of());
        assertThat(service.resetForRetry(pipe, 1).isOk()).isTrue();
        verify(store, never()).commit(any(Change[].class));
    }

    @Test
    void resetForRetry_allBelowFromIid_ok() {
        when(store.stagesIn(any(PipelineStub.class))).thenReturn(List.of(
                stage(stageStub(1), StageStatus.WAITING, StageFate.FINE),
                stage(stageStub(2), StageStatus.WAITING, StageFate.FINE)));
        assertThat(service.resetForRetry(pipe, 3).isOk()).isTrue();
        verify(store, never()).commit(any(Change[].class));
    }

    @Test
    void resetForRetry_casFailed() {
        when(store.stagesIn(any(PipelineStub.class))).thenReturn(List.of(
                stage(stageStub(2), StageStatus.WAITING, StageFate.FINE)));
        when(store.commit(any(Change[].class))).thenReturn(OptionalLong.empty());
        when(store.commit(anyList())).thenReturn(OptionalLong.empty());
        assertThat(service.resetForRetry(pipe, 1).isOk()).isFalse();
    }

    @Test
    void resetForRetry_success() {
        when(store.jobsIn(any(StageStub.class))).thenReturn(List.of(job(JobAttemptStatus.FAILED)));
        when(store.stagesIn(any(PipelineStub.class))).thenReturn(List.of(
                stage(stageStub(2), StageStatus.RUNNING, StageFate.FINE)));
        assertThat(service.resetForRetry(pipe, 1).isOk()).isTrue();

        var captor = ArgumentCaptor.<List<Change<?, ?>>>captor();
        verify(store).commit(captor.capture());
        assertThat(captor.getValue()).hasSize(1);
        var reset = (StageState) captor.getValue().getFirst().value();
        assertThat(reset.status()).isEqualTo(StageStatus.WAITING);
        assertThat(reset.fate()).isEqualTo(StageFate.FAIL);
    }
}
