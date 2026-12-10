/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.cleanup;

import org.febit.lang.protocol.IResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.febit.libci.platform.common.domain.pipeline.PipelineStatus;
import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.workflow.component.GuardMetrics;
import org.febit.libci.platform.workflow.contract.state.PipelineState;
import org.febit.libci.platform.workflow.model.state.PipelineStateRecord;
import org.febit.libci.platform.workflow.store.JobStore;
import org.febit.libci.platform.workflow.store.PipelineStore;
import org.febit.libci.platform.workflow.store.StageStore;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReconciliationServiceTest {

    @Mock
    private PipelineStore pipelineStore;
    @Mock
    private JobStore jobStore;
    @Mock
    private StageStore stageStore;
    @Mock
    private SyncService syncService;
    @Mock
    private GuardMetrics metrics;
    @Mock
    private GuardMetrics.Reconcile reconcile;

    @InjectMocks
    private ReconciliationService service;

    private static PipelineStub pipe() {
        return PipelineStub.of(1L);
    }

    private static PipelineStateRecord record() {
        return new PipelineStateRecord(
                PipelineStub.of(1L),
                PipelineState.builder()
                        .status(PipelineStatus.SUCCESS).stageCount(1).stageIid(1)
                        .initiatedAt(Instant.EPOCH)
                        .build(),
                1L);
    }

    private void givenEmptyStageAndJobStores() {
        when(stageStore.listIn(any(PipelineStub.class))).thenReturn(List.of());
        when(jobStore.listIn(any(PipelineStub.class))).thenReturn(List.of());
    }

    @Test
    void notFound_returnsErrorAndNoSync() {
        when(pipelineStore.find(any())).thenReturn(null);
        IResponse<Void> resp = service.reconcile(pipe());
        assertFalse(resp.isSuccess());
        verifyNoInteractions(syncService);
        verifyNoInteractions(reconcile);
    }

    @Test
    void allNoPatched_recordsSkipMetric() {
        when(pipelineStore.find(any())).thenReturn(record());
        when(metrics.reconcile()).thenReturn(reconcile);
        givenEmptyStageAndJobStores();
        when(syncService.patchPipeline(any(), any())).thenReturn(false);
        when(syncService.patchStages(any(), any())).thenReturn(false);
        when(syncService.patchJobs(any(), any())).thenReturn(false);

        IResponse<Void> resp = service.reconcile(pipe());

        assertTrue(resp.isSuccess());
        verify(syncService).patchPipeline(any(), any());
        verify(syncService).patchStages(any(), any());
        verify(syncService).patchJobs(any(), any());
        verify(reconcile).skip();
    }

    @Test
    void pipelinePatched_noSkipMetric() {
        when(pipelineStore.find(any())).thenReturn(record());
        givenEmptyStageAndJobStores();
        when(syncService.patchPipeline(any(), any())).thenReturn(true);
        when(syncService.patchStages(any(), any())).thenReturn(false);
        when(syncService.patchJobs(any(), any())).thenReturn(false);

        IResponse<Void> resp = service.reconcile(pipe());

        assertTrue(resp.isSuccess());
        verify(reconcile, never()).skip();
    }

    @Test
    void stagesPatched_noSkipMetric() {
        when(pipelineStore.find(any())).thenReturn(record());
        givenEmptyStageAndJobStores();
        when(syncService.patchPipeline(any(), any())).thenReturn(false);
        when(syncService.patchStages(any(), any())).thenReturn(true);
        when(syncService.patchJobs(any(), any())).thenReturn(false);

        IResponse<Void> resp = service.reconcile(pipe());

        assertTrue(resp.isSuccess());
        verify(reconcile, never()).skip();
    }

    @Test
    void jobsPatched_noSkipMetric() {
        when(pipelineStore.find(any())).thenReturn(record());
        givenEmptyStageAndJobStores();
        when(syncService.patchPipeline(any(), any())).thenReturn(false);
        when(syncService.patchStages(any(), any())).thenReturn(false);
        when(syncService.patchJobs(any(), any())).thenReturn(true);

        IResponse<Void> resp = service.reconcile(pipe());

        assertTrue(resp.isSuccess());
        verify(reconcile, never()).skip();
    }
}
