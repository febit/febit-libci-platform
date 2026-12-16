/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.repository;

import org.febit.lang.Tuple2;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.febit.libci.platform.common.domain.job.JobAttemptStatus;
import org.febit.libci.platform.common.domain.job.RunWhen;
import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.jmodel.po.JobAttemptPO;
import org.febit.libci.platform.jmodel.po.JobPO;
import org.febit.libci.platform.jmodel.po.JobPlanPO;
import org.febit.libci.platform.jmodel.po.PipelinePO;
import org.febit.libci.platform.workflow.contract.state.JobState;
import org.febit.libci.platform.workflow.repository.dao.JobAttemptDao;

import java.time.Instant;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class JobAttemptRepoTest {

    private static final long PIPELINE_ID = 7L;
    private static final long PROJECT_ID = 5L;
    private static final long JOB_ID = 31L;
    private static final long JOB_PLAN_ID = 21L;
    private static final int JOB_IID = 3;
    private static final int STAGE_IID = 2;

    @Mock
    private JobAttemptDao dao;

    @InjectMocks
    private JobAttemptRepo repo;

    private static PipelinePO pipeline() {
        var po = new PipelinePO();
        po.setId(PIPELINE_ID);
        po.setProjectId(PROJECT_ID);
        return po;
    }

    private static JobPlanPO plan() {
        var po = new JobPlanPO();
        po.setId(JOB_PLAN_ID);
        po.setIid(JOB_IID);
        po.setStageIid(STAGE_IID);
        return po;
    }

    private static JobPO job() {
        var po = new JobPO();
        po.setId(JOB_ID);
        return po;
    }

    private static JobState state(long jobId, int attempt) {
        return JobState.builder()
                .jobId(jobId)
                .stageIid(STAGE_IID)
                .jobIid(JOB_IID)
                .attempt(attempt)
                .status(JobAttemptStatus.RUNNING)
                .retryMax(0)
                .dependencies(List.of())
                .dependents(List.of())
                .when(RunWhen.ON_SUCCESS)
                .initiatedAt(Instant.EPOCH)
                .build();
    }

    private static JobAttemptPO latest() {
        var po = new JobAttemptPO();
        po.setJobId(JOB_ID);
        po.setJobIid(JOB_IID);
        po.setJobPlanId(JOB_PLAN_ID);
        po.setStageIid(STAGE_IID);
        po.setProjectId(PROJECT_ID);
        po.setPipelineId(PIPELINE_ID);
        po.setAttempt(1);
        return po;
    }

    @Test
    void createAttempts_materializesFirstAttemptRows() {

        var created = repo.createAttempts(pipeline(), List.of(Tuple2.of(plan(), job())));

        assertEquals(1, created.size());
        var po = created.getFirst();
        assertEquals(1, po.getAttempt());
        assertEquals(JobAttemptStatus.CREATED, po.getStatus());
        assertEquals(0L, po.getStatusRevision());
        assertEquals(JOB_ID, po.getJobId());
        assertEquals(JOB_PLAN_ID, po.getJobPlanId());
        assertEquals(JOB_IID, po.getJobIid());
        assertEquals(STAGE_IID, po.getStageIid());
        assertEquals(PROJECT_ID, po.getProjectId());
        assertEquals(PIPELINE_ID, po.getPipelineId());
        assertEquals(Boolean.TRUE, po.getLatest());
        assertEquals(Boolean.FALSE, po.getFailureAllowed());
        assertEquals("", po.getManualConfirmedBy());
        verify(dao).insert(created);
    }

    @Test
    void createAttempts_keepsOneRowPerTuple() {
        var otherPlan = plan();
        otherPlan.setId(22L);
        otherPlan.setIid(4);

        var created = repo.createAttempts(pipeline(), List.of(
                Tuple2.of(plan(), job()),
                Tuple2.of(otherPlan, job())
        ));

        assertThat(created).extracting(JobAttemptPO::getJobIid).containsExactly(JOB_IID, 4);
    }

    @Test
    void createForRetry_returnsEmptyWithoutStates() {
        assertTrue(repo.createForRetry(List.of()).isEmpty());
        verifyNoInteractions(dao);
    }

    @Test
    void createForRetry_copiesReferRowAndMarksNotLatest() {
        when(dao.listLatestByJobIds(List.of(JOB_ID))).thenReturn(List.of(latest()));

        var created = repo.createForRetry(List.of(state(JOB_ID, 2)));

        assertEquals(1, created.size());
        var po = created.getFirst();
        assertEquals(2, po.getAttempt());
        assertEquals(JobAttemptStatus.CREATED, po.getStatus());
        assertEquals(Boolean.FALSE, po.getLatest());
        assertEquals(JOB_ID, po.getJobId());
        assertEquals(JOB_PLAN_ID, po.getJobPlanId());
        assertEquals(JOB_IID, po.getJobIid());
        assertEquals(STAGE_IID, po.getStageIid());
        assertEquals(PROJECT_ID, po.getProjectId());
        assertEquals(PIPELINE_ID, po.getPipelineId());
        verify(dao).insertIgnoreForRetry(created);
    }

    @Test
    void createForRetry_rejectsJobsWithoutLatestAttempt() {
        when(dao.listLatestByJobIds(List.of(JOB_ID))).thenReturn(List.of());

        var ex = assertThrows(RuntimeException.class, () -> repo.createForRetry(List.of(state(JOB_ID, 2))));

        assertThat(ex).hasMessageContaining("Not all jobs has latest");
        verify(dao, never()).insertIgnoreForRetry(anyList());
    }

    @Test
    void findByPipelineAndRevisions_shortCircuitsEmptyRevisions() {
        var pipe = PipelineStub.of(PIPELINE_ID);

        assertTrue(repo.findByPipelineAndRevisions(pipe, Set.of()).isEmpty());
        verifyNoInteractions(dao);
    }

    @Test
    void findByPipelineAndRevisions_delegates() {
        var pipe = PipelineStub.of(PIPELINE_ID);
        var rows = List.of(latest());
        when(dao.findByPipelineAndRevisions(pipe, Set.of(1L, 2L))).thenReturn(rows);

        assertEquals(rows, repo.findByPipelineAndRevisions(pipe, Set.of(1L, 2L)));
    }

    @Test
    void requireTraitByAttempt_reportsMissingAttempt() {
        when(dao.findTraitByIid(JOB_ID, 1)).thenReturn(null);

        var ex = assertThrows(RuntimeException.class, () -> repo.requireTraitByAttempt(JOB_ID, 1));

        assertThat(ex).hasMessageContaining("Job-attempt not found");
    }

    @Test
    void patch_delegatesWithCurrentActor() {
        var state = state(JOB_ID, 1);
        when(dao.patch(state, 4L)).thenReturn(true);

        assertTrue(repo.patch(state, 4L));
    }

    @Test
    void listAndRunningLookupsDelegate() {
        var pipe = PipelineStub.of(PIPELINE_ID);
        var rows = List.of(latest());
        when(dao.list(pipe)).thenReturn(rows);
        when(dao.listRunningByRunner(9L)).thenReturn(rows);

        assertEquals(rows, repo.list(pipe));
        assertEquals(rows, repo.listRunningByRunner(9L));
    }
}
