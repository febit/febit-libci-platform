/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.repository.dao;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.domain.stub.JobAttemptStub;
import org.febit.libci.platform.common.domain.stub.JobStub;
import org.febit.libci.platform.jmodel.po.JobArtifactPO;
import org.febit.libci.platform.jmodel.po.JobAttemptPO;
import org.febit.libci.platform.test.db.RealPostgresTest;
import org.febit.libci.platform.test.db.SeedData;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

@RealPostgresTest
class JobArtifactDaoTest {

    private static JobAttemptPO seedAttempt(JobAttemptDao dao, long pipelineId, int jobIid, int attempt) {
        return SeedData.insertOne(dao, """
                {"projectId": 1, "pipelineId": %d, "stageIid": 1, "jobId": 100, "jobPlanId": 1000, "jobIid": %d,
                 "attempt": %d, "status": "success"}
                """.formatted(pipelineId, jobIid, attempt));
    }

    private static JobArtifactPO seedArtifact(JobArtifactDao dao, JobAttemptPO attempt, String fileName) {
        return SeedData.insertOne(dao, """
                {"jobAttemptId": "%s", "jobAttempt": %d, "pipelineId": 10, "jobId": 100, "fileName": "%s", "size": 256}
                """.formatted(attempt.getId(), attempt.getAttempt(), fileName));
    }

    @Test
    void findResolvesTheArtifactThroughTheAttemptIdentity(JobArtifactDao dao, JobAttemptDao attemptDao) {
        var attempt = seedAttempt(attemptDao, 10L, 1, 1);
        var artifact = seedArtifact(dao, attempt, "report.txt");

        var found = dao.find(JobAttemptStub.of(JobStub.of(10L, 1, 1), 1));

        assertEquals(artifact.getId(), found.getId());
        assertEquals("report.txt", found.getFileName());
        assertEquals(256L, found.getSize());
        assertEquals(attempt.getId(), found.getJobAttemptId());
    }

    @Test
    void findMissesOtherAttemptsJobIidsOrPipelines(JobArtifactDao dao, JobAttemptDao attemptDao) {
        var attempt = seedAttempt(attemptDao, 10L, 1, 1);
        seedArtifact(dao, attempt, "report.txt");

        assertNull(dao.find(JobAttemptStub.of(JobStub.of(10L, 1, 1), 2)));
        assertNull(dao.find(JobAttemptStub.of(JobStub.of(10L, 1, 9), 1)));
        assertNull(dao.find(JobAttemptStub.of(JobStub.of(99L, 1, 1), 1)));
    }

    @Test
    void findMissesWhenTheArtifactRowIsAbsent(JobArtifactDao dao, JobAttemptDao attemptDao) {
        seedAttempt(attemptDao, 10L, 1, 1);

        assertNull(dao.find(JobAttemptStub.of(JobStub.of(10L, 1, 1), 1)));
    }
}
