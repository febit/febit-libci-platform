/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.lifecycle;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.febit.common.etcd.store.SidePut;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import org.febit.libci.engine.model.plan.JobRelation;
import org.febit.libci.platform.common.domain.job.JobAttemptStatus;
import org.febit.libci.platform.common.domain.job.RunWhen;
import org.febit.libci.platform.common.domain.operation.Actor;
import org.febit.libci.platform.common.domain.stub.JobAttemptStub;
import org.febit.libci.platform.common.domain.stub.JobStub;
import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.common.domain.stub.RunnerStub;
import org.febit.libci.platform.common.domain.stub.StageStub;
import org.febit.libci.platform.common.domain.workflow.StageFate;
import org.febit.libci.platform.workflow.contract.model.ClaimedJob;
import org.febit.libci.platform.workflow.contract.model.JobClaimResult;
import org.febit.libci.platform.workflow.contract.model.JobReport;
import org.febit.libci.platform.workflow.contract.state.JobState;
import org.febit.libci.platform.workflow.model.state.JobStateRecord;
import org.febit.libci.platform.workflow.store.JobStore;
import org.febit.libci.platform.workflow.store.LifecycleStateStore;
import org.febit.libci.platform.workflow.store.StoreCodecs;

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
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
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
    private JobStore jobStore;
    @Mock
    private LifecycleStateStore store;
    @Mock
    private LifecycleSupport support;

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
        var enricher = new StateEnricher(actor);
        service = new JobLifecycle(store, enricher, support);
        when(store.buildChange(any(JobStub.class), any(JobState.class), anyLong())).thenAnswer(inv ->
                SidePut.ofCas(StoreCodecs.JOB, inv.getArgument(0), inv.getArgument(1), inv.getArgument(2)));
        when(store.buildRelationsChange(any(JobStub.class), any(JobState.class), anyList())).thenReturn(List.of());
        when(store.commit(any(SidePut[].class))).thenReturn(OptionalLong.of(1L));
        when(store.commit(anyList())).thenReturn(OptionalLong.of(1L));
    }

    @Test
    void cancel_notFound_throws() {
        when(store.find(any(JobAttemptStub.class))).thenReturn(null);
        assertThatThrownBy(() -> service.cancel(attempt(), "r"))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("not found");
        verify(store, never()).commit(any(SidePut[].class));
    }

    @Test
    void cancel_notCancelable_returnsDisallowedByState() {
        when(store.find(any(JobAttemptStub.class))).thenReturn(record(JobAttemptStatus.SUCCESS));
        var resp = service.cancel(attempt(), "r");
        assertEquals(422, resp.toResponse().getStatus());
        verify(store, never()).commit(any(SidePut[].class));
    }

    @Test
    void cancel_running_toCanceling_noRelationsChange() {
        when(store.find(any(JobAttemptStub.class))).thenReturn(record(JobAttemptStatus.RUNNING));
        var resp = service.cancel(attempt(), "r");
        assertTrue(resp.isOk());
        verify(store).commit(anyList());
        verify(store, never()).buildRelationsChange(any(JobStub.class), any(JobState.class), anyList());
    }

    @Test
    void cancel_scheduled_toCanceled_writesDependents() {
        when(store.find(any(JobAttemptStub.class))).thenReturn(record(JobAttemptStatus.SCHEDULED));
        var resp = service.cancel(attempt(), "r");
        assertTrue(resp.isOk());
        verify(store).buildRelationsChange(any(JobStub.class), any(JobState.class), anyList());
    }

    @Test
    void cancelByStage_terminalJobsWriteDependents() {
        var stage = StageStub.of(PipelineStub.of(1L), 1);
        var rel = new JobRelation(1, 2, true, false);
        var base = record(JobAttemptStatus.SCHEDULED);
        var cancelable = new JobStateRecord(base.key(),
                base.value().toBuilder().dependents(List.of(rel)).build(), base.revision());
        when(store.jobsIn(stage)).thenReturn(List.of(cancelable));

        var resp = service.cancelByStage(stage, "r");

        assertTrue(resp.isOk());
        verify(store).buildRelationsChange(
                eq(stub()), any(JobState.class), argThat(list -> list.contains(rel)));
    }

    @Test
    void cancel_casConflict_returnsCasFailed() {
        when(store.find(any(JobAttemptStub.class))).thenReturn(record(JobAttemptStatus.RUNNING));
        when(store.commit(any(SidePut[].class))).thenReturn(OptionalLong.empty());
        when(store.commit(anyList())).thenReturn(OptionalLong.empty());
        var resp = service.cancel(attempt(), "r");
        assertFalse(resp.isOk());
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
        var resp = service.confirmManual(attempt());
        assertEquals(422, resp.toResponse().getStatus());
        verify(store, never()).commit(any(SidePut[].class));
    }

    @Test
    void confirmManual_waitManualConfirm_success() {
        when(store.find(any(JobAttemptStub.class))).thenReturn(record(JobAttemptStatus.MANUAL));
        var resp = service.confirmManual(attempt());
        assertTrue(resp.isOk());
        verify(store).commit(any(SidePut[].class));
    }

    @Test
    void confirmManual_casConflict_returnsCasFailed() {
        when(store.find(any(JobAttemptStub.class))).thenReturn(record(JobAttemptStatus.MANUAL));
        when(store.commit(any(SidePut[].class))).thenReturn(OptionalLong.empty());
        when(store.commit(anyList())).thenReturn(OptionalLong.empty());
        var resp = service.confirmManual(attempt());
        assertFalse(resp.isOk());
    }

    @Test
    void complete_terminal_isIdempotent() {
        when(store.find(any(JobAttemptStub.class))).thenReturn(record(JobAttemptStatus.SUCCESS));

        var result = service.complete(JobReport.builder()
                .stub(attempt())
                .status(JobAttemptStatus.SUCCESS)
                .completedAt(Instant.EPOCH)
                .build());

        assertTrue(result.isOk());
        verify(store, never()).commit(any(SidePut[].class));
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
        var resp = service.promoteDelayed(attempt());
        assertEquals(409, resp.toResponse().getStatus());
        verify(store, never()).commit(any(SidePut[].class));
    }

    @Test
    void promoteDelayed_delayed_success() {
        when(store.find(any(JobAttemptStub.class))).thenReturn(record(JobAttemptStatus.DELAYED));
        var resp = service.promoteDelayed(attempt());
        assertTrue(resp.isOk());
        verify(store).commit(any(SidePut[].class));
    }

    @Test
    void promoteDelayed_casConflict_returnsCasFailed() {
        when(store.find(any(JobAttemptStub.class))).thenReturn(record(JobAttemptStatus.DELAYED));
        when(store.commit(any(SidePut[].class))).thenReturn(OptionalLong.empty());
        when(store.commit(anyList())).thenReturn(OptionalLong.empty());
        var resp = service.promoteDelayed(attempt());
        assertFalse(resp.isOk());
    }

    @Test
    void batchInitialRetry_empty_returnsOk() {
        var resp = service.batchInitialRetry(List.of());
        assertTrue(resp.isOk());
        verify(store, never()).commit(any(SidePut[].class));
    }

    @Test
    void batchInitialRetry_success_returnsChanged() {
        var jobs = List.of(record(JobAttemptStatus.FAILED), record(JobAttemptStatus.FAILED));
        var resp = service.batchInitialRetry(jobs);
        assertTrue(resp.isOk());
        verify(store).initRetry(anyList());
        verify(store).commit(anyList());
    }

    @Test
    void batchInitialRetry_casConflict_returnsCasFailed() {
        var jobs = List.of(record(JobAttemptStatus.FAILED));
        when(store.commit(any(SidePut[].class))).thenReturn(OptionalLong.empty());
        when(store.commit(anyList())).thenReturn(OptionalLong.empty());
        var resp = service.batchInitialRetry(jobs);
        assertFalse(resp.isOk());
    }

    @Test
    void recoverSkippedForRetry_emptyList() {
        when(store.jobsIn(any(PipelineStub.class))).thenReturn(List.of());
        var resp = service.recoverSkippedForRetry(PipelineStub.of(1L), 2);
        assertTrue(resp.isOk());
        verify(store, never()).commit(any(SidePut[].class));
    }

    @Test
    void recoverSkippedForRetry_filtersAndRecovers() {
        var skippedEligible = record(JobAttemptStatus.SKIPPED, RunWhen.ON_SUCCESS, null, 2);
        var notSkipped = record(JobAttemptStatus.SUCCESS, RunWhen.ON_SUCCESS, null, 2);
        var skippedBelow = record(JobAttemptStatus.SKIPPED, RunWhen.ON_SUCCESS, null, 1);
        when(store.jobsIn(any(PipelineStub.class)))
                .thenReturn(List.of(skippedEligible, notSkipped, skippedBelow));

        var resp = service.recoverSkippedForRetry(PipelineStub.of(1L), 2);

        assertTrue(resp.isOk());
        var captor = ArgumentCaptor.<List<SidePut<?, ?>>>captor();
        verify(store).commit(captor.capture());
        assertThat(captor.getValue()).hasSize(1);
        var recovered = (JobState) captor.getValue().getFirst().value();
        assertEquals(JobAttemptStatus.CREATED, recovered.status());
        assertEquals(1, recovered.attempt());
        assertNull(recovered.result());
    }

    @Test
    void recoverSkippedForRetry_casConflict_returnsCasFailed() {
        when(store.jobsIn(any(PipelineStub.class)))
                .thenReturn(List.of(record(JobAttemptStatus.SKIPPED, RunWhen.ON_SUCCESS, null, 2)));
        when(store.commit(any(SidePut[].class))).thenReturn(OptionalLong.empty());
        when(store.commit(anyList())).thenReturn(OptionalLong.empty());
        var resp = service.recoverSkippedForRetry(PipelineStub.of(1L), 2);
        assertFalse(resp.isOk());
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
    void claim_success_returnsClaimedJob() {
        when(store.find(any(JobAttemptStub.class))).thenReturn(record(JobAttemptStatus.SCHEDULED));
        var result = service.claim(attempt(), mock(RunnerStub.class));
        assertInstanceOf(ClaimedJob.class, result);
    }

    @Test
    void claim_casConflict() {
        when(store.find(any(JobAttemptStub.class))).thenReturn(record(JobAttemptStatus.SCHEDULED));
        when(store.commit(any(SidePut[].class))).thenReturn(OptionalLong.empty());
        when(store.commit(anyList())).thenReturn(OptionalLong.empty());
        assertSame(JobClaimResult.Rejected.CAS_CONFLICT, service.claim(attempt(), mock(RunnerStub.class)));
    }

    @Test
    void dispatchDelayed_delegatesToSupport() {
        var stage = StageStub.of(PipelineStub.of(1L), 1);
        var delayed = record(JobAttemptStatus.CREATED, RunWhen.DELAYED, Duration.ofSeconds(5), 1);

        service.dispatchInStage(stage, StageFate.FINE, List.of(delayed));

        verify(support).delay(any(JobAttemptStub.class), any(Instant.class));
    }

    @Test
    void dispatchByFate_skipWritesDependents() {
        var stage = StageStub.of(PipelineStub.of(1L), 1);
        var rel = new JobRelation(1, 2, true, false);
        var base = record(JobAttemptStatus.CREATED, RunWhen.ON_FAILURE, null, 1);
        var skippable = new JobStateRecord(base.key(),
                base.value().toBuilder().dependents(List.of(rel)).build(), base.revision());

        service.dispatchInStage(stage, StageFate.FINE, List.of(skippable));

        verify(store).buildRelationsChange(
                eq(stub()), any(JobState.class), argThat(list -> list.contains(rel)));
    }

    @Test
    void dispatchManual_entersManualWait() {
        var stage = StageStub.of(PipelineStub.of(1L), 1);
        var manual = record(JobAttemptStatus.CREATED, RunWhen.MANUAL, null, 1);

        service.dispatchInStage(stage, StageFate.FINE, List.of(manual));

        var transitions = capturedTransitions();
        assertThat(transitions).hasSize(1);
        assertSame(JobAttemptStatus.MANUAL, transitions.getFirst().status());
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

        service.dispatchInStage(stage, StageFate.FINE, List.of(confirmed));

        var transitions = capturedTransitions();
        assertThat(transitions).hasSize(1);
        assertSame(JobAttemptStatus.SCHEDULED, transitions.getFirst().status());
    }

    private List<JobState> capturedTransitions() {
        var captor = ArgumentCaptor.<List<SidePut<?, ?>>>captor();
        verify(store).commit(captor.capture());
        return captor.getValue().stream()
                .map(side -> (JobState) side.value())
                .toList();
    }
}
