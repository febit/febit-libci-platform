/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository.dao;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.domain.job.JobAttemptStatus;
import org.febit.libci.platform.jmodel.po.JobAttemptPO;
import org.febit.libci.platform.test.db.RealPostgresTest;
import org.febit.libci.platform.test.db.SeedData;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.junit.jupiter.api.Assertions.*;

/**
 * {@code latest} is maintained by a table trigger (max attempt per job), so never seed it.
 */
@RealPostgresTest
class JobAttemptDaoTest {

    private static List<JobAttemptPO> seedTwoAttemptsOfJob100(JobAttemptDao dao) {
        return SeedData.insertAll(dao, """
                [{"projectId": 1, "pipelineId": 10, "stageIid": 1, "jobId": 100, "jobPlanId": 1000, "jobIid": 1,
                  "attempt": 1, "status": "failed"},
                 {"projectId": 1, "pipelineId": 10, "stageIid": 1, "jobId": 100, "jobPlanId": 1000, "jobIid": 1,
                  "attempt": 2, "status": "success"},
                 {"projectId": 1, "pipelineId": 10, "stageIid": 1, "jobId": 200, "jobPlanId": 2000, "jobIid": 2,
                  "attempt": 1, "status": "success"}]
                """);
    }

    @Test
    void listByJobIdReturnsEveryAttempt(JobAttemptDao dao) {
        seedTwoAttemptsOfJob100(dao);

        assertThat(dao.listByJobId(100L)).extracting(JobAttemptPO::getAttempt)
                .containsExactlyInAnyOrder(1, 2);
        assertThat(dao.listByJobId(999L)).isEmpty();
    }

    @Test
    void listLatestByJobIdsPicksHighestAttemptOfEachJob(JobAttemptDao dao) {
        seedTwoAttemptsOfJob100(dao);

        var latest = dao.listLatestByJobIds(List.of(100L, 200L));

        assertThat(latest).extracting(JobAttemptPO::getJobId, JobAttemptPO::getAttempt)
                .containsExactlyInAnyOrder(tuple(100L, 2), tuple(200L, 1));
    }

    @Test
    void listLatestByJobIdsOnEmptyInputReturnsEmpty(JobAttemptDao dao) {
        assertThat(dao.listLatestByJobIds(List.of())).isEmpty();
    }

    @Test
    void listLatestByPipelineIdPicksHighestAttemptOfEachJob(JobAttemptDao dao) {
        seedTwoAttemptsOfJob100(dao);

        var latest = dao.listLatestByPipelineId(10L);

        assertThat(latest).extracting(JobAttemptPO::getJobId, JobAttemptPO::getAttempt)
                .containsExactlyInAnyOrder(tuple(100L, 2), tuple(200L, 1));
        assertThat(dao.listLatestByPipelineId(99L)).isEmpty();
    }

    @Test
    void findByJobIdAndAttemptResolvesStatusAndOwner(JobAttemptDao dao) {
        var rows = seedTwoAttemptsOfJob100(dao);
        var second = rows.get(1);

        var found = dao.findByJobIdAndAttempt(100L, 2);

        assertEquals(second.getId(), found.getId());
        assertEquals(JobAttemptStatus.SUCCESS, dao.findStatusByJobIdAndAttempt(100L, 2));
        assertEquals(JobAttemptStatus.FAILED, dao.findStatusByJobIdAndAttempt(100L, 1));
        assertEquals(1L, dao.findProjectIdById(second.getId()));

        assertNull(dao.findByJobIdAndAttempt(100L, 9));
        assertNull(dao.findStatusByJobIdAndAttempt(100L, 9));
        assertNull(dao.findProjectIdById(UUID.randomUUID()));
    }
}
