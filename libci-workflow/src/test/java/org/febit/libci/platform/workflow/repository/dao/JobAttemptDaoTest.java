/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.repository.dao;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.domain.job.JobAttemptStatus;
import org.febit.libci.platform.common.domain.job.RunWhen;
import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.common.util.Millis;
import org.febit.libci.platform.common.util.Uuid7;
import org.febit.libci.platform.jmodel.po.JobAttemptPO;
import org.febit.libci.platform.test.db.RealPostgresTest;
import org.febit.libci.platform.test.db.SeedData;
import org.febit.libci.platform.workflow.contract.state.JobState;
import org.febit.libci.platform.workflow.contract.state.Result;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.junit.jupiter.api.Assertions.*;

/**
 * {@code latest} is maintained by a statement trigger (max attempt per job), so never seed it.
 */
@RealPostgresTest
class JobAttemptDaoTest {

    private static final long JOB_ID = 100L;
    private static final long PIPELINE_ID = 10L;

    private static List<JobAttemptPO> seedTwoAttemptsOfJob100(JobAttemptDao dao) {
        return SeedData.insertAll(dao, """
                [{"projectId": 1, "pipelineId": 10, "stageIid": 1, "jobId": 100, "jobPlanId": 1000, "jobIid": 1,
                  "attempt": 1, "status": "failed"},
                 {"projectId": 1, "pipelineId": 10, "stageIid": 1, "jobId": 100, "jobPlanId": 1000, "jobIid": 1,
                  "attempt": 2, "status": "success"},
                 {"projectId": 1, "pipelineId": 10, "stageIid": 2, "jobId": 200, "jobPlanId": 2000, "jobIid": 2,
                  "attempt": 1, "status": "success"}]
                """);
    }

    private static JobAttemptPO seed(JobAttemptDao dao, String json) {
        return SeedData.insertOne(dao, json);
    }

    private static JobState state(JobAttemptStatus status) {
        return JobState.builder()
                .jobId(JOB_ID)
                .stageIid(1)
                .jobIid(1)
                .attempt(1)
                .status(status)
                .retryMax(0)
                .dependencies(List.of())
                .dependents(List.of())
                .when(RunWhen.ALWAYS)
                .initiatedAt(Instant.parse("2026-01-01T00:00:00Z"))
                .build();
    }

    @Test
    void triggerMarksOnlyTheHighestAttemptAsLatest(JobAttemptDao dao) {
        var rows = seedTwoAttemptsOfJob100(dao);

        assertFalse(dao.findById(rows.get(0).getId()).getLatest());
        assertTrue(dao.findById(rows.get(1).getId()).getLatest());
        assertTrue(dao.findById(rows.get(2).getId()).getLatest());
    }

    @Test
    void findTraitByIidResolvesTheAttemptIdentity(JobAttemptDao dao) {
        var rows = seedTwoAttemptsOfJob100(dao);
        var second = rows.get(1);

        var trait = dao.findTraitByIid(JOB_ID, 2);

        assertEquals(second.getId(), trait.getId());
        assertEquals(JOB_ID, trait.getJobId());
        assertEquals(1, trait.getJobIid());
        assertEquals(1, trait.getStageIid());
        assertEquals(PIPELINE_ID, trait.getPipelineId());
        assertEquals(2, trait.getAttempt());

        assertNull(dao.findTraitByIid(JOB_ID, 9));
        assertNull(dao.findTraitByIid(999L, 1));
    }

    @Test
    void listReturnsEveryAttemptOfThatPipeline(JobAttemptDao dao) {
        seedTwoAttemptsOfJob100(dao);

        assertThat(dao.list(PipelineStub.of(PIPELINE_ID))).hasSize(3);
        assertThat(dao.list(PipelineStub.of(99L))).isEmpty();
    }

    @Test
    void listRunningByRunnerMatchesRunnerAndRunningStatusTogether(JobAttemptDao dao) {
        seed(dao, """
                {"projectId": 1, "pipelineId": 10, "stageIid": 1, "jobId": 100, "jobPlanId": 1000, "jobIid": 1,
                 "runnerId": 7, "status": "running"}
                """);
        seed(dao, """
                {"projectId": 1, "pipelineId": 10, "stageIid": 1, "jobId": 200, "jobPlanId": 2000, "jobIid": 2,
                 "runnerId": 7, "status": "success"}
                """);
        seed(dao, """
                {"projectId": 1, "pipelineId": 10, "stageIid": 1, "jobId": 300, "jobPlanId": 3000, "jobIid": 3,
                 "runnerId": 8, "status": "running"}
                """);

        assertThat(dao.listRunningByRunner(7L))
                .extracting(JobAttemptPO::getJobId)
                .containsExactly(100L);
        assertThat(dao.listRunningByRunner(8L))
                .extracting(JobAttemptPO::getJobId)
                .containsExactly(300L);
        assertThat(dao.listRunningByRunner(9L)).isEmpty();
    }

    @Test
    void findByPipelineAndRevisionsMatchesPipelineAndRevisionTogether(JobAttemptDao dao) {
        var rows = seedTwoAttemptsOfJob100(dao);
        var stub = PipelineStub.of(PIPELINE_ID);
        assertTrue(dao.patch(state(JobAttemptStatus.SUCCESS).toBuilder()
                .jobId(200L)
                .jobIid(2)
                .stageIid(2)
                .build(), 5));

        assertThat(dao.findByPipelineAndRevisions(stub, List.of(0L)))
                .extracting(JobAttemptPO::getJobId)
                .containsExactlyInAnyOrder(rows.get(0).getJobId(), rows.get(1).getJobId());
        assertThat(dao.findByPipelineAndRevisions(stub, List.of(5L)))
                .extracting(JobAttemptPO::getJobId)
                .containsExactly(200L);
        assertThat(dao.findByPipelineAndRevisions(PipelineStub.of(99L), List.of(0L))).isEmpty();
    }

    @Test
    void findByPipelineAndRevisionsOnEmptyInputReturnsEmpty(JobAttemptDao dao) {
        seedTwoAttemptsOfJob100(dao);

        assertThat(dao.findByPipelineAndRevisions(PipelineStub.of(PIPELINE_ID), List.of())).isEmpty();
    }

    @Test
    void listLatestByJobIdsPicksHighestAttemptOfEachJob(JobAttemptDao dao) {
        seedTwoAttemptsOfJob100(dao);

        var latest = dao.listLatestByJobIds(List.of(JOB_ID, 200L));

        assertThat(latest).extracting(JobAttemptPO::getJobId, JobAttemptPO::getAttempt)
                .containsExactlyInAnyOrder(tuple(JOB_ID, 2), tuple(200L, 1));
    }

    @Test
    void listLatestByJobIdsOnEmptyInputReturnsEmpty(JobAttemptDao dao) {
        assertThat(dao.listLatestByJobIds(List.of())).isEmpty();
    }

    @Test
    void insertIgnoreForRetrySkipsDuplicateJobAttempt(JobAttemptDao dao) {
        var existing = seed(dao, """
                {"projectId": 1, "pipelineId": 10, "stageIid": 1, "jobId": 100, "jobPlanId": 1000, "jobIid": 1,
                 "attempt": 2, "status": "created"}
                """);

        var now = Millis.now();
        var duplicate = new JobAttemptPO();
        duplicate.setId(Uuid7.next(now));
        duplicate.setCreatedAt(now);
        duplicate.setJobId(existing.getJobId());
        duplicate.setJobIid(existing.getJobIid());
        duplicate.setJobPlanId(existing.getJobPlanId());
        duplicate.setStageIid(existing.getStageIid());
        duplicate.setPipelineId(existing.getPipelineId());
        duplicate.setProjectId(existing.getProjectId());
        duplicate.setAttempt(existing.getAttempt());
        duplicate.setStatus(JobAttemptStatus.CREATED);
        duplicate.setStatusRevision(0L);
        duplicate.setLatest(false);
        duplicate.setFailureAllowed(false);
        duplicate.setManualConfirmedBy("");

        dao.insertIgnoreForRetry(List.of(duplicate));

        assertThat(dao.list(PipelineStub.of(PIPELINE_ID)))
                .extracting(JobAttemptPO::getJobId, JobAttemptPO::getAttempt)
                .containsExactly(tuple(JOB_ID, 2));
    }

    @Test
    void cancelUnfinishedTouchesOnlyLatestRunningOrCancelingAttempts(JobAttemptDao dao) {
        var rows = SeedData.insertAll(dao, """
                [{"projectId": 1, "pipelineId": 10, "stageIid": 1, "jobId": 100, "jobPlanId": 1000, "jobIid": 1,
                  "attempt": 1, "status": "failed"},
                 {"projectId": 1, "pipelineId": 10, "stageIid": 1, "jobId": 100, "jobPlanId": 1000, "jobIid": 1,
                  "attempt": 2, "status": "running"}]
                """);
        var completedAt = Instant.parse("2026-01-01T00:10:00Z");

        assertEquals(1, dao.cancelUnfinished(PipelineStub.of(PIPELINE_ID), completedAt));

        var superseded = dao.findById(rows.get(0).getId());
        assertEquals(JobAttemptStatus.FAILED, superseded.getStatus());
        assertNull(superseded.getCompletedAt());

        var latest = dao.findById(rows.get(1).getId());
        assertEquals(JobAttemptStatus.CANCELED, latest.getStatus());
        assertEquals(PipelineDao.ORPHAN_TERMINAL_REVISION, latest.getStatusRevision());
        assertEquals(completedAt, latest.getCompletedAt());

        assertEquals(0, dao.cancelUnfinished(PipelineStub.of(PIPELINE_ID), completedAt));
    }

    @Test
    void failUnfinishedTouchesOnlyLatestRunningOrCancelingAttempts(JobAttemptDao dao) {
        var running = seed(dao, """
                {"projectId": 1, "pipelineId": 10, "stageIid": 1, "jobId": 100, "jobPlanId": 1000, "jobIid": 1,
                 "status": "running"}
                """);
        var canceling = seed(dao, """
                {"projectId": 1, "pipelineId": 10, "stageIid": 1, "jobId": 200, "jobPlanId": 2000, "jobIid": 2,
                 "status": "canceling"}
                """);
        var success = seed(dao, """
                {"projectId": 1, "pipelineId": 10, "stageIid": 1, "jobId": 300, "jobPlanId": 3000, "jobIid": 3,
                 "status": "success"}
                """);

        assertEquals(2, dao.failUnfinished(PipelineStub.of(PIPELINE_ID), Instant.now()));

        assertEquals(JobAttemptStatus.FAILED, dao.findById(running.getId()).getStatus());
        assertEquals(JobAttemptStatus.FAILED, dao.findById(canceling.getId()).getStatus());
        assertEquals(JobAttemptStatus.SUCCESS, dao.findById(success.getId()).getStatus());
    }

    @Test
    void skipNotStartedTouchesOnlyLatestSkippableAttempts(JobAttemptDao dao) {
        var created = seed(dao, """
                {"projectId": 1, "pipelineId": 10, "stageIid": 1, "jobId": 100, "jobPlanId": 1000, "jobIid": 1,
                 "status": "created"}
                """);
        var running = seed(dao, """
                {"projectId": 1, "pipelineId": 10, "stageIid": 1, "jobId": 200, "jobPlanId": 2000, "jobIid": 2,
                 "status": "running"}
                """);
        var skipped = seed(dao, """
                {"projectId": 1, "pipelineId": 10, "stageIid": 1, "jobId": 300, "jobPlanId": 3000, "jobIid": 3,
                 "status": "skipped"}
                """);

        assertEquals(1, dao.skipNotStarted(PipelineStub.of(PIPELINE_ID), Instant.now()));

        assertEquals(JobAttemptStatus.SKIPPED, dao.findById(created.getId()).getStatus());
        assertEquals(JobAttemptStatus.RUNNING, dao.findById(running.getId()).getStatus());
        assertEquals(0L, dao.findById(skipped.getId()).getStatusRevision());
    }

    @Test
    void skipNotStartedIgnoresSupersededAttempts(JobAttemptDao dao) {
        var rows = seedTwoAttemptsOfJob100(dao);

        assertEquals(0, dao.skipNotStarted(PipelineStub.of(PIPELINE_ID), Instant.now()));

        assertEquals(JobAttemptStatus.FAILED, dao.findById(rows.get(0).getId()).getStatus());
    }

    @Test
    void patchWritesStatusTimestampsResultAndRunner(JobAttemptDao dao) {
        var po = seed(dao, """
                {"projectId": 1, "pipelineId": 10, "stageIid": 1, "jobId": 100, "jobPlanId": 1000, "jobIid": 1,
                 "attempt": 1, "status": "running"}
                """);
        var scheduledAt = Instant.parse("2026-01-01T00:00:00Z");
        var startedAt = Instant.parse("2026-01-01T00:00:10Z");
        var manualConfirmedAt = Instant.parse("2026-01-01T00:00:20Z");
        var completedAt = Instant.parse("2026-01-01T00:01:00Z");

        var state = state(JobAttemptStatus.SUCCESS).toBuilder()
                .runnerId(55L)
                .scheduledAt(scheduledAt)
                .startedAt(startedAt)
                .manualConfirmedAt(manualConfirmedAt)
                .completedAt(completedAt)
                .result(Result.builder()
                        .failureAllowed(true)
                        .shouldRetry(false)
                        .exitCode(7)
                        .failureReason("boom")
                        .checksum("checksum-1")
                        .sizeBytes(2048L)
                        .build())
                .build();

        assertTrue(dao.patch(state, 3));

        var after = dao.findById(po.getId());
        assertEquals(JobAttemptStatus.SUCCESS, after.getStatus());
        assertEquals(3L, after.getStatusRevision());
        assertEquals(55L, after.getRunnerId());
        assertEquals(scheduledAt, after.getScheduledAt());
        assertEquals(startedAt, after.getStartedAt());
        assertEquals(manualConfirmedAt, after.getManualConfirmedAt());
        assertEquals(completedAt, after.getCompletedAt());
        assertTrue(after.getFailureAllowed());
        assertEquals(7, after.getExitCode());
        assertEquals("boom", after.getFailureReason());
        assertEquals("checksum-1", after.getTraceChecksum());
        assertEquals(2048L, after.getTraceSizeBytes());
    }

    @Test
    void patchWritesOperatorIdsFromState(JobAttemptDao dao) {
        var po = seed(dao, """
                {"projectId": 1, "pipelineId": 10, "stageIid": 1, "jobId": 100, "jobPlanId": 1000, "jobIid": 1,
                 "attempt": 1, "status": "running"}
                """);
        var state = state(JobAttemptStatus.CANCELING).toBuilder()
                .manualConfirmedBy("user:7")
                .canceledBy("user:9")
                .build();

        assertTrue(dao.patch(state, 2));

        var after = dao.findById(po.getId());
        assertEquals("user:7", after.getManualConfirmedBy());
        assertEquals("user:9", after.getCanceledBy());
    }

    @Test
    void patchLeavesOperatorIdsUntouchedWhenStateHasNone(JobAttemptDao dao) {
        var po = seed(dao, """
                {"projectId": 1, "pipelineId": 10, "stageIid": 1, "jobId": 100, "jobPlanId": 1000, "jobIid": 1,
                 "attempt": 1, "status": "running", "manualConfirmedBy": "user:7", "canceledBy": "user:9"}
                """);

        assertTrue(dao.patch(state(JobAttemptStatus.CANCELING), 2));

        var after = dao.findById(po.getId());
        assertEquals("user:7", after.getManualConfirmedBy());
        assertEquals("user:9", after.getCanceledBy());
    }

    @Test
    void patchClearsResultWhenStateHasNoneButKeepsRunner(JobAttemptDao dao) {
        var po = seed(dao, """
                {"projectId": 1, "pipelineId": 10, "stageIid": 1, "jobId": 100, "jobPlanId": 1000, "jobIid": 1,
                 "attempt": 1, "status": "running", "runnerId": 9, "failureReason": "previous", "exitCode": 1}
                """);

        assertTrue(dao.patch(state(JobAttemptStatus.CANCELING), 1));

        var after = dao.findById(po.getId());
        assertEquals(JobAttemptStatus.CANCELING, after.getStatus());
        assertEquals(9L, after.getRunnerId());
        // Result columns follow the time columns: a null result clears prior failure data,
        // which is what recoverSkipped relies on when reviving a SKIPPED/FAILED attempt.
        assertNull(after.getFailureReason());
        assertNull(after.getExitCode());
    }

    @Test
    void patchOnStaleRevisionOrUnknownAttemptReportsNothingWritten(JobAttemptDao dao) {
        var po = seed(dao, """
                {"projectId": 1, "pipelineId": 10, "stageIid": 1, "jobId": 100, "jobPlanId": 1000, "jobIid": 1,
                 "attempt": 1, "status": "running"}
                """);
        assertTrue(dao.patch(state(JobAttemptStatus.SUCCESS), 4));

        assertFalse(dao.patch(state(JobAttemptStatus.FAILED), 4));
        assertFalse(dao.patch(state(JobAttemptStatus.FAILED).toBuilder().attempt(9).build(), 5));

        assertEquals(JobAttemptStatus.SUCCESS, dao.findById(po.getId()).getStatus());
    }
}
