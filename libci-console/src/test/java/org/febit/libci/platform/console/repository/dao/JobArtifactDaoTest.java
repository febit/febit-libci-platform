/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository.dao;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.jmodel.po.JobArtifactPO;
import org.febit.libci.platform.test.db.RealPostgresTest;
import org.febit.libci.platform.test.db.SeedData;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@RealPostgresTest
class JobArtifactDaoTest {

    private static final UUID ATTEMPT_A = UUID.fromString("00000000-0000-0000-0000-000000000101");
    private static final UUID ATTEMPT_B = UUID.fromString("00000000-0000-0000-0000-000000000102");

    private static void seed(
            JobArtifactDao dao, long jobId, int attempt, UUID attemptId, String fileName) {
        SeedData.insertOne(dao, """
                {"jobAttemptId": "%s", "jobAttempt": %d, "pipelineId": 1, "jobId": %d, "fileName": "%s"}
                """.formatted(attemptId, attempt, jobId, fileName));
    }

    @Test
    void listByJobIdAndAttemptFiltersByBothColumns(JobArtifactDao dao) {
        seed(dao, 100L, 1, ATTEMPT_A, "first.txt");
        seed(dao, 100L, 2, ATTEMPT_B, "second.txt");
        seed(dao, 200L, 1, ATTEMPT_A, "other-job.txt");

        assertThat(dao.listByJobIdAndAttempt(100L, 1))
                .extracting(JobArtifactPO::getFileName)
                .containsExactly("first.txt");
        assertThat(dao.listByJobIdAndAttempt(100L, 2))
                .extracting(JobArtifactPO::getFileName)
                .containsExactly("second.txt");

        assertThat(dao.listByJobIdAndAttempt(100L, 9)).isEmpty();
        assertThat(dao.listByJobIdAndAttempt(999L, 1)).isEmpty();
    }
}
