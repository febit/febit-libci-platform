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
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.febit.libci.platform.common.domain.pipeline.PipelineStatus;
import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.jmodel.po.PipelinePO;
import org.febit.libci.platform.workflow.component.GuardMetrics;
import org.febit.libci.platform.workflow.contract.state.PipelineState;
import org.febit.libci.platform.workflow.model.state.PipelineStateRecord;
import org.febit.libci.platform.workflow.repository.PipelineRepo;
import org.febit.libci.platform.workflow.store.HoldoutStore;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class HoldoutSyncServiceTest {

    @Mock
    private PipelineRepo pipelineRepo;
    @Mock
    private HoldoutStore holdoutStore;
    @Mock
    private SyncService syncService;
    @Mock
    private GuardMetrics metrics;
    @Mock
    private GuardMetrics.Holdouts holdouts;

    @InjectMocks
    private HoldoutSyncService service;

    private static PipelineStub pipe() {
        return PipelineStub.of(1L);
    }

    private static PipelineStateRecord state() {
        return new PipelineStateRecord(
                pipe(),
                PipelineState.builder()
                        .status(PipelineStatus.RUNNING)
                        .stageCount(1)
                        .stageIid(1)
                        .initiatedAt(Instant.now())
                        .build(),
                0L);
    }

    @BeforeEach
    void setUp() {
        when(metrics.holdouts()).thenReturn(holdouts);
    }

    private void givenNoHoldoutRows() {
        when(holdoutStore.stages(any())).thenReturn(List.of());
        when(holdoutStore.jobs(any())).thenReturn(List.of());
    }

    @Test
    void dbNotFound_returnsErrorAndNoHoldoutSync() {
        when(pipelineRepo.find(any())).thenReturn(null);

        IResponse<Void> resp = service.sync(pipe());

        assertFalse(resp.isSuccess());
        verify(holdouts).apiSyncFail();
        verifyNoInteractions(syncService);
        verifyNoInteractions(holdoutStore);
    }

    @Test
    void holdoutNotFound_returnsErrorAndNoSync() {
        when(pipelineRepo.find(any())).thenReturn(new PipelinePO());
        when(holdoutStore.find(any())).thenReturn(null);

        IResponse<Void> resp = service.sync(pipe());

        assertFalse(resp.isSuccess());
        verify(holdouts).apiSyncFail();
        verifyNoInteractions(syncService);
    }

    @Test
    void allNoPatched_recordsSkipMetric() {
        when(pipelineRepo.find(any())).thenReturn(new PipelinePO());
        when(holdoutStore.find(any())).thenReturn(state());
        givenNoHoldoutRows();
        when(syncService.patchPipeline(any(), any())).thenReturn(false);
        when(syncService.patchStages(any(), any())).thenReturn(false);
        when(syncService.patchJobs(any(), any())).thenReturn(false);

        IResponse<Void> resp = service.sync(pipe());

        assertTrue(resp.isSuccess());
        verify(syncService).patchPipeline(any(), any());
        verify(syncService).patchStages(any(), any());
        verify(syncService).patchJobs(any(), any());
        verify(holdoutStore).delete(any());
        verify(holdouts).skip();
        verify(holdouts).apiSyncOk();
    }

    @Test
    void anyPatched_noSkipMetric() {
        when(pipelineRepo.find(any())).thenReturn(new PipelinePO());
        when(holdoutStore.find(any())).thenReturn(state());
        givenNoHoldoutRows();
        when(syncService.patchPipeline(any(), any())).thenReturn(true);
        when(syncService.patchStages(any(), any())).thenReturn(false);
        when(syncService.patchJobs(any(), any())).thenReturn(false);

        IResponse<Void> resp = service.sync(pipe());

        assertTrue(resp.isSuccess());
        verify(holdouts, never()).skip();
        verify(holdouts).apiSyncOk();
    }

    @Test
    void stagesReadFailure_recordsFailMetricAndDoesNotDelete() {
        when(pipelineRepo.find(any())).thenReturn(new PipelinePO());
        when(holdoutStore.find(any())).thenReturn(state());
        when(holdoutStore.stages(any())).thenThrow(new IllegalStateException("etcd down"));

        assertThrows(IllegalStateException.class, () -> service.sync(pipe()));

        verify(holdouts).apiSyncFail();
        verify(holdoutStore, never()).delete(any());
        verify(holdouts, never()).apiSyncOk();
    }

    @Test
    void patchPipelineFailure_recordsFailMetricAndDoesNotDelete() {
        when(pipelineRepo.find(any())).thenReturn(new PipelinePO());
        when(holdoutStore.find(any())).thenReturn(state());
        when(syncService.patchPipeline(any(), any())).thenThrow(new IllegalStateException("db down"));

        assertThrows(IllegalStateException.class, () -> service.sync(pipe()));

        verify(holdouts).apiSyncFail();
        verify(holdoutStore, never()).delete(any());
        verify(holdouts, never()).apiSyncOk();
    }

    @Test
    void deleteFailure_recordsFailMetricAndPropagates() {
        when(pipelineRepo.find(any())).thenReturn(new PipelinePO());
        when(holdoutStore.find(any())).thenReturn(state());
        givenNoHoldoutRows();
        when(syncService.patchPipeline(any(), any())).thenReturn(false);
        when(syncService.patchStages(any(), any())).thenReturn(false);
        when(syncService.patchJobs(any(), any())).thenReturn(false);
        when(holdoutStore.delete(any())).thenThrow(new IllegalStateException("etcd down"));

        assertThrows(IllegalStateException.class, () -> service.sync(pipe()));

        verify(holdouts).apiSyncFail();
        verify(holdouts, never()).apiSyncOk();
    }
}
