/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.contract.model;

import org.junit.jupiter.api.Test;
import org.tabletest.junit.TableTest;

import org.febit.libci.platform.common.domain.job.JobAttemptStatus;
import org.febit.libci.platform.common.domain.job.RunWhen;
import org.febit.libci.platform.common.domain.stub.JobStub;
import org.febit.libci.platform.jmodel.po.JobAttemptPO;
import org.febit.libci.platform.workflow.contract.state.JobState;
import org.febit.libci.platform.workflow.contract.state.Result;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

class JobStateVOTest {

    private static final long JOB_ID = 100L;
    private static final Instant STARTED_AT = Instant.parse("2026-01-02T03:04:05Z");
    private static final Instant COMPLETED_AT = Instant.parse("2026-01-02T04:00:00Z");
    private static final JobStub STUB = new JobStub(7L, 2, 3);

    private static JobState state(JobAttemptStatus status, Result result) {
        return JobState.builder()
                .jobId(JOB_ID)
                .stageIid(2)
                .jobIid(3)
                .attempt(1)
                .status(status)
                .retryMax(0)
                .runnerId(9L)
                .result(result)
                .dependencies(List.of())
                .dependents(List.of())
                .when(RunWhen.ON_SUCCESS)
                .initiatedAt(STARTED_AT)
                .startedAt(STARTED_AT)
                .completedAt(status.isTerminal() ? COMPLETED_AT : null)
                .build();
    }

    @Test
    void of_copiesIdentityAndTimestamps() {
        var vo = JobStateVO.of(STUB, state(JobAttemptStatus.RUNNING, null));

        assertEquals(JOB_ID, vo.getJobId());
        assertEquals(7L, vo.getPipelineId());
        assertEquals(3, vo.getIid());
        assertEquals(2, vo.getStageIid());
        assertEquals(1, vo.getAttempt());
        assertEquals(JobAttemptStatus.RUNNING, vo.getStatus());
        assertEquals(9L, vo.getRunnerId());
        assertEquals(STARTED_AT, vo.getStartedAt());
    }

    @Test
    void of_skipsCompletionFieldsWhileRunning() {
        var vo = JobStateVO.of(STUB, state(JobAttemptStatus.RUNNING, Result.builder()
                .exitCode(0)
                .failureReason("ignored")
                .build()));

        assertNull(vo.getCompletedAt());
        assertNull(vo.getExitCode());
        assertNull(vo.getFailureReason());
    }

    @Test
    void of_copiesResultWhenTerminal() {
        var vo = JobStateVO.of(STUB, state(JobAttemptStatus.FAILED, Result.builder()
                .exitCode(137)
                .failureReason("killed")
                .build()));

        assertEquals(COMPLETED_AT, vo.getCompletedAt());
        assertEquals(137, vo.getExitCode());
        assertEquals("killed", vo.getFailureReason());
    }

    @Test
    void of_toleratesTerminalStateWithoutResult() {
        var vo = JobStateVO.of(STUB, state(JobAttemptStatus.CANCELED, null));

        assertEquals(COMPLETED_AT, vo.getCompletedAt());
        assertNull(vo.getExitCode());
        assertNull(vo.getFailureReason());
    }

    @Test
    void of_carriesRevision() {
        var vo = JobStateVO.of(STUB, state(JobAttemptStatus.RUNNING, null), 42L);

        assertEquals(42L, vo.getRevision());
    }

    @Test
    void of_mapsAttemptPo() {
        var po = new JobAttemptPO();
        po.setJobId(JOB_ID);
        po.setPipelineId(7L);
        po.setJobIid(3);
        po.setStageIid(2);
        po.setAttempt(1);
        po.setStatus(JobAttemptStatus.SUCCESS);
        po.setRunnerId(9L);
        po.setStartedAt(STARTED_AT);
        po.setCompletedAt(COMPLETED_AT);
        po.setExitCode(0);
        po.setFailureReason(null);
        po.setStatusRevision(5L);

        var vo = JobStateVO.of(po);

        assertEquals(JOB_ID, vo.getJobId());
        assertEquals(7L, vo.getPipelineId());
        assertEquals(3, vo.getIid());
        assertEquals(2, vo.getStageIid());
        assertEquals(1, vo.getAttempt());
        assertEquals(JobAttemptStatus.SUCCESS, vo.getStatus());
        assertEquals(0, vo.getExitCode());
        assertEquals(COMPLETED_AT, vo.getCompletedAt());
        assertEquals(5L, vo.getRevision());
    }

    @Test
    void of_mapsAttemptPoWithoutCompletionWhileRunning() {
        var po = new JobAttemptPO();
        po.setJobId(JOB_ID);
        po.setPipelineId(7L);
        po.setJobIid(3);
        po.setStageIid(2);
        po.setAttempt(1);
        po.setStatus(JobAttemptStatus.RUNNING);
        po.setExitCode(null);
        po.setStatusRevision(5L);

        var vo = JobStateVO.of(po);

        assertNull(vo.getCompletedAt());
        assertNull(vo.getExitCode());
        assertEquals(5L, vo.getRevision());
    }

    @Test
    void attemptStub_carriesAddressOfAttempt() {
        var vo = JobStateVO.of(STUB, state(JobAttemptStatus.RUNNING, null));

        var attempt = vo.attemptStub();

        assertEquals(7L, attempt.pipelineId());
        assertEquals(2, attempt.stageIid());
        assertEquals(3, attempt.jobIid());
    }

    @TableTest("""
            Scenario         | status    | expectScheduled
            scheduled status | SCHEDULED | true
            running status   | RUNNING   | false
            """)
    void isScheduledOnlyForScheduledStatus(JobAttemptStatus status, boolean expectScheduled) {
        assertThat(JobStateVO.of(STUB, state(status, null)).isScheduled())
                .as("status=%s", status)
                .isEqualTo(expectScheduled);
    }
}
