/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.repository.dao;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.jmodel.po.JobPO;
import org.febit.libci.platform.test.db.RealPostgresTest;
import org.febit.libci.platform.test.db.SeedData;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@RealPostgresTest
class JobDaoTest {

    private static final Long REPO_ID = 9101L;

    private static List<JobPO> seed(JobDao dao) {
        return SeedData.insertAll(dao, """
                [{"projectId": 1, "gitRepoId": %s, "pipelineId": 10, "pipelinePlanId": 10,
                  "jobPlanId": 1000, "iid": 1, "name": "build"},
                 {"projectId": 1, "gitRepoId": %s, "pipelineId": 10, "pipelinePlanId": 10,
                  "jobPlanId": 2000, "iid": 2, "name": "test"}]
                """.formatted(REPO_ID, REPO_ID));
    }

    @Test
    void listByIdsReturnsOnlyRequestedRows(JobDao dao) {
        var rows = seed(dao);

        assertThat(dao.listByIds(List.of(rows.getFirst().getId())))
                .extracting(JobPO::getName)
                .containsExactly("build");
        assertThat(dao.listByIds(List.of(rows.get(0).getId(), rows.get(1).getId()))).hasSize(2);
        assertThat(dao.listByIds(List.of(-1L))).isEmpty();
    }

    @Test
    void listByIdsOnEmptyInputReturnsEmpty(JobDao dao) {
        seed(dao);

        assertThat(dao.listByIds(List.of())).isEmpty();
    }
}
