/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository.dao;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.test.db.RealPostgresTest;
import org.febit.libci.platform.test.db.SeedData;

import static org.assertj.core.api.Assertions.assertThat;

@RealPostgresTest
class ProjectStarDaoTest {

    private static void seedStar(ProjectStarDao dao, long accountId, long projectId) {
        SeedData.insertOne(dao, """
                {"accountId": %d, "projectId": %d}
                """.formatted(accountId, projectId));
    }

    @Test
    void listProjectIdsByAccountScopesByAccount(ProjectStarDao dao) {
        seedStar(dao, 1L, 100L);
        seedStar(dao, 1L, 200L);
        seedStar(dao, 2L, 300L);

        assertThat(dao.listProjectIdsByAccount(1L)).containsExactlyInAnyOrder(100L, 200L);
        assertThat(dao.listProjectIdsByAccount(2L)).containsExactly(300L);
        assertThat(dao.listProjectIdsByAccount(3L)).isEmpty();
    }

    @Test
    void insertIfAbsentKeepsTheExistingStar(ProjectStarDao dao) {
        seedStar(dao, 1L, 100L);

        dao.insertIfAbsent(1L, 100L);

        assertThat(dao.listAll()).hasSize(1);
        assertThat(dao.listProjectIdsByAccount(1L)).containsExactly(100L);
    }

    @Test
    void insertIfAbsentStarsNewProject(ProjectStarDao dao) {
        seedStar(dao, 1L, 100L);

        dao.insertIfAbsent(1L, 200L);

        assertThat(dao.listProjectIdsByAccount(1L)).containsExactlyInAnyOrder(100L, 200L);
    }

    @Test
    void deleteByAccountAndProjectRemovesOnlyThatStar(ProjectStarDao dao) {
        seedStar(dao, 1L, 100L);
        seedStar(dao, 1L, 200L);
        seedStar(dao, 2L, 100L);

        dao.deleteByAccountAndProject(1L, 100L);

        assertThat(dao.listProjectIdsByAccount(1L)).containsExactly(200L);
        assertThat(dao.listProjectIdsByAccount(2L)).containsExactly(100L);
    }
}
