/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository.dao;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.jmodel.po.JobPO;
import org.febit.libci.platform.test.db.RealPostgresTest;
import org.febit.libci.platform.test.db.SeedData;

import static org.junit.jupiter.api.Assertions.*;

@RealPostgresTest
class JobDaoTest {

    private static final Long REPO = 9101L;

    private static JobPO seed(JobDao dao) {
        return SeedData.insertOne(dao, """
                {"projectId": 100, "gitRepoId": %s, "pipelineId": 10, "pipelinePlanId": 100,
                 "jobPlanId": 1000, "iid": 1, "name": "build"}
                """.formatted(REPO));
    }

    @Test
    void findByIdResolvesTheRow(JobDao dao) {
        var po = seed(dao);

        var found = dao.findById(po.getId());
        assertEquals(100L, found.getProjectId());
        assertEquals(1, found.getIid());
        assertEquals("build", found.getName());

        assertNull(dao.findById(999L));
    }

    @Test
    void findProjectIdByIdResolvesOwner(JobDao dao) {
        var po = seed(dao);

        assertEquals(100L, dao.findProjectIdById(po.getId()));
        assertNull(dao.findProjectIdById(999L));
    }
}
