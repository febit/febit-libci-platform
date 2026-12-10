/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.repository;

import org.febit.lang.protocol.BusinessException;
import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.domain.artifact.DotenvReport;
import org.febit.libci.platform.common.domain.stub.JobAttemptStub;
import org.febit.libci.platform.common.domain.stub.JobStub;
import org.febit.libci.platform.jmodel.po.JobAttemptPO;
import org.febit.libci.platform.runner.coordinator.model.artifact.ArtifactMetadata;
import org.febit.libci.platform.runner.coordinator.repository.dao.JobArtifactDao;
import org.febit.libci.platform.runner.coordinator.repository.dao.JobAttemptDao;
import org.febit.libci.platform.test.db.RealPostgresTest;
import org.febit.libci.platform.test.db.SeedData;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

@RealPostgresTest
class JobArtifactRepoTest {

    private static final JobAttemptStub STUB = JobAttemptStub.of(JobStub.of(10L, 1, 1), 2);

    private static JobAttemptPO seedAttempt(JobAttemptDao dao) {
        return SeedData.insertOne(dao, """
                {"projectId": 1, "pipelineId": 10, "stageIid": 1, "jobId": 100, "jobPlanId": 1000, "jobIid": 1,
                 "attempt": 2, "status": "success"}
                """);
    }

    private static ArtifactMetadata metadata() {
        return ArtifactMetadata.builder()
                .size(4096)
                .attempt(STUB)
                .filename("report.txt")
                .checksum("sum-1")
                .expireIn("1 week")
                .format("zip")
                .type("archive")
                .build();
    }

    @Test
    void createCopiesTheAttemptIdentityAndTheMetadata(JobArtifactDao dao, JobAttemptDao attemptDao) {
        var attempt = seedAttempt(attemptDao);
        var repo = new JobArtifactRepo(dao, attemptDao);

        var created = repo.create(STUB, metadata(), "store/path/1", List.of(new DotenvReport(".env", List.of())));

        assertEquals(attempt.getId(), created.getJobAttemptId());
        assertEquals(2, created.getJobAttempt());
        assertEquals(10L, created.getPipelineId());
        assertEquals(100L, created.getJobId());
        assertEquals(4096L, created.getSize());
        assertEquals("report.txt", created.getFileName());
        assertEquals("sum-1", created.getChecksum());
        assertEquals("1 week", created.getExpireIn());
        assertEquals("zip", created.getFormat());
        assertEquals("archive", created.getType());
        assertEquals("store/path/1", created.getStorePath());
        assertNotNull(created.getDotenvReports());

        var stored = dao.find(STUB);
        assertEquals(created.getId(), stored.getId());
        assertEquals(4096L, stored.getSize());
    }

    @Test
    void createRequiresTheAttempt(JobArtifactDao dao, JobAttemptDao attemptDao) {
        var repo = new JobArtifactRepo(dao, attemptDao);

        assertThatThrownBy(() -> repo.create(STUB, metadata(), "store/path/1", List.of()))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Job-attempt not found");
    }

    @Test
    void requireResolvesThroughTheAttemptStub(JobArtifactDao dao, JobAttemptDao attemptDao) {
        seedAttempt(attemptDao);
        var repo = new JobArtifactRepo(dao, attemptDao);
        repo.create(STUB, metadata(), "store/path/1", List.of());

        assertEquals("report.txt", repo.require(STUB).getFileName());
    }

    @Test
    void requireReportsAMissingArtifact(JobArtifactDao dao, JobAttemptDao attemptDao) {
        seedAttempt(attemptDao);
        var repo = new JobArtifactRepo(dao, attemptDao);

        assertThatThrownBy(() -> repo.require(STUB))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Job-artifact not found");
    }
}
