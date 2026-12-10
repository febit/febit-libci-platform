/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.cleanup;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.febit.libci.platform.common.domain.job.JobAttemptStatus;
import org.febit.libci.platform.common.domain.job.RunWhen;
import org.febit.libci.platform.common.domain.pipeline.PipelineStatus;
import org.febit.libci.platform.common.domain.stub.JobStub;
import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.common.domain.stub.StageStub;
import org.febit.libci.platform.jmodel.po.JobAttemptPO;
import org.febit.libci.platform.jmodel.po.PipelinePO;
import org.febit.libci.platform.jmodel.po.StagePO;
import org.febit.libci.platform.workflow.contract.state.JobState;
import org.febit.libci.platform.workflow.contract.state.PipelineState;
import org.febit.libci.platform.workflow.contract.state.StageState;
import org.febit.libci.platform.workflow.model.state.JobStateRecord;
import org.febit.libci.platform.workflow.model.state.PipelineStateRecord;
import org.febit.libci.platform.workflow.model.state.StageStateRecord;
import org.febit.libci.platform.workflow.repository.JobAttemptRepo;
import org.febit.libci.platform.workflow.repository.PipelineRepo;
import org.febit.libci.platform.workflow.repository.StageRepo;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SyncServiceTest {

    private static final PipelineStub PIPE = PipelineStub.of(100L);

    @Mock
    private PipelineRepo pipelineRepo;
    @Mock
    private StageRepo stageRepo;
    @Mock
    private JobAttemptRepo attemptRepo;

    @InjectMocks
    private SyncService service;

    private static StageStateRecord stageRecord(int stageIid, long revision) {
        var state = StageState.ofWaiting();
        return new StageStateRecord(StageStub.of(PIPE, stageIid), state, revision);
    }

    private static JobStateRecord jobRecord(long revision) {
        var job = JobStub.of(PIPE.pipelineId(), 1, 1);
        var state = JobState.builder()
                .jobId(1L).stageIid(1).jobIid(1).attempt(1)
                .status(JobAttemptStatus.SUCCESS)
                .retryMax(0)
                .dependencies(List.of()).dependents(List.of())
                .when(RunWhen.ALWAYS)
                .initiatedAt(Instant.EPOCH)
                .build();
        return new JobStateRecord(job, state, revision);
    }

    private static JobAttemptPO dbAttemptPo(long statusRevision) {
        var db = new JobAttemptPO();
        db.setPipelineId(PIPE.pipelineId());
        db.setStageIid(1);
        db.setJobIid(1);
        db.setAttempt(1);
        db.setStatusRevision(statusRevision);
        return db;
    }

    private static PipelineStateRecord pipelineRecord(long revision) {
        var state = PipelineState.builder()
                .status(PipelineStatus.SUCCESS)
                .stageCount(1).stageIid(1)
                .initiatedAt(Instant.EPOCH)
                .build();
        return new PipelineStateRecord(PIPE, state, revision);
    }

    private static StagePO dbStage(int stageIid, long statusRevision) {
        var db = new StagePO();
        db.setStageIid(stageIid);
        db.setStatusRevision(statusRevision);
        return db;
    }

    @Test
    void patchPipeline_patchedWhenRepoSucceeds_returnsTrue() {
        var state = pipelineRecord(1L);
        when(pipelineRepo.patch(any(), any(), anyLong())).thenReturn(true);

        assertTrue(service.patchPipeline(PIPE, state));
    }

    @Test
    void patchPipeline_notPatchedWhenDbAlreadyCurrent_returnsFalse() {
        var state = pipelineRecord(1L);
        var db = new PipelinePO();
        db.setStatusRevision(2L);
        when(pipelineRepo.patch(any(), any(), anyLong())).thenReturn(false);
        when(pipelineRepo.find(PIPE)).thenReturn(db);

        assertFalse(service.patchPipeline(PIPE, state));
    }

    @Test
    void patchPipeline_dbMissing_throws() {
        var state = pipelineRecord(1L);
        when(pipelineRepo.patch(any(), any(), anyLong())).thenReturn(false);
        when(pipelineRepo.find(PIPE)).thenReturn(null);

        assertThrows(RuntimeException.class, () -> service.patchPipeline(PIPE, state));
    }

    @Test
    void patchStages_patchesWhenStateNewerThanDb_returnsTrue() {
        var state = stageRecord(1, 20);
        var db = dbStage(1, 10L);
        when(stageRepo.listByPipeline(PIPE)).thenReturn(List.of(db));
        when(stageRepo.patch(any(), any(), anyLong())).thenReturn(true);

        assertTrue(service.patchStages(PIPE, List.of(state)));
        verify(stageRepo).patch(any(), any(), anyLong());
    }

    @Test
    void patchStages_skipsWhenDbAtLeastStateRevision_returnsFalse() {
        var state = stageRecord(1, 5);
        var db = dbStage(1, 10L);
        when(stageRepo.listByPipeline(PIPE)).thenReturn(List.of(db));

        assertFalse(service.patchStages(PIPE, List.of(state)));
        verify(stageRepo, never()).patch(any(), any(), anyLong());
    }

    @Test
    void patchStages_emptyList_returnsFalseWithoutRepoCall() {
        assertFalse(service.patchStages(PIPE, List.of()));
        verify(stageRepo, never()).listByPipeline(any());
    }

    @Test
    void patchJobs_patchesWhenStateNewerThanDb_returnsTrue() {
        var state = jobRecord(20);
        var db = dbAttemptPo(10L);
        when(attemptRepo.findByPipelineAndRevisions(any(), any())).thenReturn(List.of(db));
        when(attemptRepo.patch(any(), anyLong())).thenReturn(true);

        assertTrue(service.patchJobs(PIPE, List.of(state)));
        verify(attemptRepo).patch(any(), anyLong());
    }

    @Test
    void patchJobs_skipsWhenDbAtLeastStateRevision_returnsFalse() {
        var state = jobRecord(5);
        var db = dbAttemptPo(10L);
        when(attemptRepo.findByPipelineAndRevisions(any(), any())).thenReturn(List.of(db));

        assertFalse(service.patchJobs(PIPE, List.of(state)));
        verify(attemptRepo, never()).patch(any(), anyLong());
    }

    @Test
    void patchJobs_dbMissingAfterPatchFails_throws() {
        var state = jobRecord(20);
        when(attemptRepo.findByPipelineAndRevisions(any(), any())).thenReturn(List.of(dbAttemptPo(10L)));
        when(attemptRepo.patch(any(), anyLong())).thenReturn(false);
        when(attemptRepo.findByAttempt(any())).thenReturn(null);

        assertThrows(RuntimeException.class, () -> service.patchJobs(PIPE, List.of(state)));
    }
}
