/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.repository;

import org.febit.lang.protocol.BusinessException;
import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.domain.job.JobAttemptStatus;
import org.febit.libci.platform.common.domain.stub.JobAttemptStub;
import org.febit.libci.platform.common.domain.stub.JobStub;
import org.febit.libci.platform.runner.coordinator.repository.dao.JobAttemptDao;
import org.febit.libci.platform.test.db.RealPostgresTest;
import org.febit.libci.platform.test.db.SeedData;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.*;

@RealPostgresTest
class JobAttemptRepoTest {

    private static void seedAttempt(JobAttemptDao dao) {
        SeedData.insertOne(dao, """
                {"projectId": 1, "pipelineId": 10, "stageIid": 3, "jobId": 100, "jobPlanId": 1000, "jobIid": 7,
                 "attempt": 2, "status": "success"}
                """);
    }

    @Test
    void requireByJobIdResolvesTheWholeRow(JobAttemptDao dao) {
        seedAttempt(dao);

        var po = new JobAttemptRepo(dao).require(100L, 2);

        assertEquals(10L, po.getPipelineId());
        assertEquals(3, po.getStageIid());
        assertEquals(7, po.getJobIid());
        assertEquals(2, po.getAttempt());
        assertEquals(JobAttemptStatus.SUCCESS, po.getStatus());
        assertTrue(po.getLatest());
        assertEquals(JobAttemptStub.of(po), new JobAttemptStub(10L, 3, 7, 2));
    }

    @Test
    void requireStatusReadsTheColumnOfThatAttempt(JobAttemptDao dao) {
        seedAttempt(dao);

        assertEquals(JobAttemptStatus.SUCCESS, new JobAttemptRepo(dao).requireStatus(100L, 2));
    }

    @Test
    void requireReturnsTheRowForTheStub(JobAttemptDao dao) {
        seedAttempt(dao);
        var stub = JobAttemptStub.of(JobStub.of(10L, 3, 7), 2);

        assertEquals(100L, new JobAttemptRepo(dao).require(stub).getJobId());
    }

    @Test
    void requireReportsAMissingAttempt(JobAttemptDao dao) {
        seedAttempt(dao);

        assertThatThrownBy(() -> new JobAttemptRepo(dao).require(JobAttemptStub.of(JobStub.of(10L, 3, 7), 9)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Job-attempt not found");
    }

    @Test
    void requireByJobIdAndStatusReportMissingRows(JobAttemptDao dao) {
        var repo = new JobAttemptRepo(dao);

        assertThatThrownBy(() -> repo.require(100L, 2))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Job-attempt not found: 100#2");
        assertThatThrownBy(() -> repo.requireStatus(100L, 2))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Job-attempt not found: 100#2");
    }
}
