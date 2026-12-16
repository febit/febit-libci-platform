/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.cleanup;

import org.febit.lang.protocol.IResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import org.febit.libci.platform.common.domain.job.JobAttemptStatus;
import org.febit.libci.platform.common.domain.job.RunWhen;
import org.febit.libci.platform.common.domain.pipeline.PipelineStatus;
import org.febit.libci.platform.common.domain.stub.JobStub;
import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.workflow.component.GuardMetrics;
import org.febit.libci.platform.workflow.component.etcd.RuntimeStateUnreadableException;
import org.febit.libci.platform.workflow.contract.state.CleanupState;
import org.febit.libci.platform.workflow.contract.state.JobState;
import org.febit.libci.platform.workflow.contract.state.PipelineState;
import org.febit.libci.platform.workflow.model.state.CleanupStateRecord;
import org.febit.libci.platform.workflow.model.state.JobStateRecord;
import org.febit.libci.platform.workflow.model.state.PipelineStateRecord;
import org.febit.libci.platform.workflow.store.CleanupStore;
import org.febit.libci.platform.workflow.store.JobStore;

import java.time.Instant;
import java.util.List;
import java.util.OptionalLong;

import static org.febit.libci.platform.test.mock.GenericMocks.mockResponse;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class PipelineCleanupServiceTest {

    @Mock
    private ReconciliationService reconciliation;
    @Mock
    private CleanupEtcdSupport etcd;
    @Mock
    private CleanupStore cleanupStore;
    @Mock
    private JobStore jobStore;
    @Mock
    private GuardMetrics metrics;
    @Mock
    private GuardMetrics.Reconcile reconcile;
    @Mock
    private GuardMetrics.Cleanup cleanup;
    @Mock
    private GuardMetrics.Holdouts holdouts;

    @InjectMocks
    private PipelineCleanupService service;

    private static PipelineStub pipe() {
        return PipelineStub.of(1L);
    }

    private static PipelineStateRecord pipeRecord() {
        return new PipelineStateRecord(
                PipelineStub.of(1L),
                PipelineState.builder()
                        .status(PipelineStatus.SUCCESS).stageCount(1).stageIid(1)
                        .initiatedAt(Instant.EPOCH)
                        .build(),
                7L);
    }

    private static CleanupStateRecord cleanupRecord(CleanupState state) {
        return new CleanupStateRecord(PipelineStub.of(1L), state, 1L);
    }

    private static JobStateRecord jobRecord(boolean terminal) {
        var state = JobState.builder()
                .jobId(1L).stageIid(1).jobIid(1).attempt(1)
                .status(terminal ? JobAttemptStatus.SUCCESS : JobAttemptStatus.RUNNING)
                .retryMax(0)
                .dependencies(List.of()).dependents(List.of())
                .when(RunWhen.ON_SUCCESS)
                .initiatedAt(Instant.EPOCH)
                .build();
        return new JobStateRecord(JobStub.of(1L, 1, 1), state, 1L);
    }

    private static IResponse<Void> failedResponse(String msg) {
        var resp = mockResponse(Void.class);
        when(resp.isFailed()).thenReturn(true);
        when(resp.getMessage()).thenReturn(msg);
        return resp;
    }

    private static IResponse<Void> okResponse() {
        var resp = mockResponse(Void.class);
        when(resp.isFailed()).thenReturn(false);
        return resp;
    }

    @BeforeEach
    void setUp() {
        when(metrics.reconcile()).thenReturn(reconcile);
        when(metrics.cleanup()).thenReturn(cleanup);
        when(metrics.holdouts()).thenReturn(holdouts);
        when(etcd.revisionOf(any())).thenReturn(OptionalLong.of(9L));
        when(cleanupStore.cas(any(), any(), anyLong())).thenReturn(OptionalLong.of(2L));
    }

    @Test
    void holdoutFallbackAlreadySet_skipsEarly() {
        when(cleanupStore.find(any())).thenReturn(cleanupRecord(CleanupState.init().markHoldoutFallback()));

        service.cleanup(pipe(), pipeRecord());

        verifyNoInteractions(reconciliation);
        verify(etcd, never()).casBatchDelete(any(), anyLong());
    }

    @Test
    void cleanupStateAbsent_createsWithZeroRevision() {
        when(cleanupStore.find(any())).thenReturn(null);
        var reconcileResp = failedResponse("boom");
        when(reconciliation.reconcile(any())).thenReturn(reconcileResp);

        service.cleanup(pipe(), pipeRecord());

        verify(cleanupStore).cas(any(), any(), Mockito.eq(0L));
    }

    @Test
    void reconcileFailed_recordsFailure_noFallbackWhenBelowThreshold() {
        when(cleanupStore.find(any())).thenReturn(cleanupRecord(CleanupState.init()));
        var reconcileResp = failedResponse("boom");
        when(reconciliation.reconcile(any())).thenReturn(reconcileResp);

        service.cleanup(pipe(), pipeRecord());

        verify(reconcile).fail();
        verify(cleanupStore).cas(any(), any(), anyLong());
        verify(etcd, never()).casBatchDelete(any(), anyLong());
        verify(holdouts, never()).fallback();
    }

    @Test
    void reconcileFailed_thresholdMet_triggersHoldoutFallback() {
        when(cleanupStore.find(any())).thenReturn(
                cleanupRecord(CleanupState.init().withReconcileFailures(5)));
        var reconcileResp = failedResponse("boom");
        when(reconciliation.reconcile(any())).thenReturn(reconcileResp);
        when(etcd.copyToHoldout(any(), anyLong())).thenReturn(true);

        service.cleanup(pipe(), pipeRecord());

        verify(reconcile).fail();
        verify(holdouts).fallback();
        verify(etcd).copyToHoldout(any(), anyLong());
        verify(cleanupStore, Mockito.atLeast(2)).cas(any(), any(), anyLong());
    }

    @Test
    void conditionsNotMet_returnsBeforeDelete() {
        when(cleanupStore.find(any())).thenReturn(cleanupRecord(CleanupState.init()));
        var reconcileResp = okResponse();
        when(reconciliation.reconcile(any())).thenReturn(reconcileResp);
        var nonTerminal = jobRecord(false);
        when(jobStore.listIn(any(PipelineStub.class))).thenReturn(List.of(nonTerminal));

        service.cleanup(pipe(), pipeRecord());

        verify(etcd, never()).casBatchDelete(any(), anyLong());
        verify(cleanup, never()).success();
        verify(cleanup, never()).deleteFail();
    }

    @Test
    void casDeleteSuccess_recordsSuccessMetric() {
        when(cleanupStore.find(any())).thenReturn(cleanupRecord(CleanupState.init()));
        var reconcileResp = okResponse();
        when(reconciliation.reconcile(any())).thenReturn(reconcileResp);
        var terminal = jobRecord(true);
        when(jobStore.listIn(any(PipelineStub.class))).thenReturn(List.of(terminal));
        when(etcd.casBatchDelete(any(), anyLong())).thenReturn(true);

        service.cleanup(pipe(), pipeRecord());

        verify(cleanup).success();
        verify(cleanupStore, never()).cas(any(), any(), anyLong());
        verify(holdouts, never()).fallback();
    }

    @Test
    void casDeleteFailure_recordsDeleteFailure_noFallbackBelowThreshold() {
        when(cleanupStore.find(any())).thenReturn(cleanupRecord(CleanupState.init()));
        var reconcileResp = okResponse();
        when(reconciliation.reconcile(any())).thenReturn(reconcileResp);
        var terminal = jobRecord(true);
        when(jobStore.listIn(any(PipelineStub.class))).thenReturn(List.of(terminal));
        when(etcd.casBatchDelete(any(), anyLong())).thenReturn(false);

        service.cleanup(pipe(), pipeRecord());

        verify(cleanup).deleteFail();
        verify(cleanupStore).cas(any(), any(), anyLong());
        verify(holdouts, never()).fallback();
    }

    @Test
    void casDeleteFailure_thresholdMet_triggersHoldoutFallback() {
        when(cleanupStore.find(any())).thenReturn(
                cleanupRecord(CleanupState.init().withDeleteFailures(2)));
        var reconcileResp = okResponse();
        when(reconciliation.reconcile(any())).thenReturn(reconcileResp);
        var terminal = jobRecord(true);
        when(jobStore.listIn(any(PipelineStub.class))).thenReturn(List.of(terminal));
        when(etcd.casBatchDelete(any(), anyLong())).thenReturn(false);
        when(etcd.copyToHoldout(any(), anyLong())).thenReturn(true);

        service.cleanup(pipe(), pipeRecord());

        verify(cleanup).deleteFail();
        verify(holdouts).fallback();
        verify(etcd).copyToHoldout(any(), anyLong());
    }

    @Test
    void casDeleteFailure_thresholdMet_copyToHoldoutFailed_retriesNextCycle() {
        when(cleanupStore.find(any())).thenReturn(
                cleanupRecord(CleanupState.init().withDeleteFailures(2)));
        var reconcileResp = okResponse();
        when(reconciliation.reconcile(any())).thenReturn(reconcileResp);
        var terminal = jobRecord(true);
        when(jobStore.listIn(any(PipelineStub.class))).thenReturn(List.of(terminal));
        when(etcd.casBatchDelete(any(), anyLong())).thenReturn(false);
        when(etcd.copyToHoldout(any(), anyLong())).thenReturn(false);

        service.cleanup(pipe(), pipeRecord());
        service.cleanup(pipe(), pipeRecord());

        verify(cleanup, Mockito.times(2)).deleteFail();
        verify(holdouts, never()).fallback();
        verify(etcd, Mockito.times(2)).copyToHoldout(any(), anyLong());
        var captor = ArgumentCaptor.forClass(CleanupState.class);
        verify(cleanupStore, Mockito.atLeast(2)).cas(any(), captor.capture(), anyLong());
        assertFalse(captor.getValue().isInHoldoutFallback());
    }

    @Test
    void fallbackDeferredWhenRevisionUnreadable() {
        when(cleanupStore.find(any())).thenReturn(
                cleanupRecord(CleanupState.init().withDeleteFailures(2)));
        var reconcileResp = okResponse();
        when(reconciliation.reconcile(any())).thenReturn(reconcileResp);
        when(jobStore.listIn(any(PipelineStub.class))).thenReturn(List.of(jobRecord(true)));
        when(etcd.casBatchDelete(any(), anyLong())).thenReturn(false);
        when(etcd.revisionOf(any())).thenThrow(
                new RuntimeStateUnreadableException("etcd unavailable", null));

        service.cleanup(pipe(), pipeRecord());

        verify(etcd, never()).copyToHoldout(any(), anyLong());
        verify(holdouts, never()).fallback();
    }

    @Test
    void casConflict_dropsUpdateWithoutFallback() {
        when(cleanupStore.find(any())).thenReturn(
                cleanupRecord(CleanupState.init().withReconcileFailures(5)));
        var reconcileResp = failedResponse("boom");
        when(reconciliation.reconcile(any())).thenReturn(reconcileResp);
        when(cleanupStore.cas(any(), any(), anyLong())).thenReturn(OptionalLong.empty());

        service.cleanup(pipe(), pipeRecord());

        verify(reconcile).fail();
        verify(cleanupStore).cas(any(), any(), anyLong());
        verify(etcd, never()).copyToHoldout(any(), anyLong());
        verify(holdouts, never()).fallback();
    }

    @Test
    void conditionsMet_emptyJobs() {
        when(jobStore.listIn(any(PipelineStub.class))).thenReturn(List.of());
        assertTrue(service.allCleanupConditionsMet(pipe()));
    }

    @Test
    void conditionsMet_allTerminal() {
        var a = jobRecord(true);
        var b = jobRecord(true);
        when(jobStore.listIn(any(PipelineStub.class))).thenReturn(List.of(a, b));
        assertTrue(service.allCleanupConditionsMet(pipe()));
    }

    @Test
    void conditionsMet_hasNonTerminal() {
        var a = jobRecord(true);
        var b = jobRecord(false);
        when(jobStore.listIn(any(PipelineStub.class))).thenReturn(List.of(a, b));
        assertFalse(service.allCleanupConditionsMet(pipe()));
    }
}
