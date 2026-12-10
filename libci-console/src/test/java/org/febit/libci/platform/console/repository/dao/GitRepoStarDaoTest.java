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
class GitRepoStarDaoTest {

    private static final Long REPO_A = 9101L;
    private static final Long REPO_B = 9102L;

    private static void seedStar(GitRepoStarDao dao, long accountId, Long repoId) {
        SeedData.insertOne(dao, """
                {"accountId": %d, "repoId": %s}
                """.formatted(accountId, repoId));
    }

    @Test
    void listGitRepoIdsByAccountScopesByAccount(GitRepoStarDao dao) {
        seedStar(dao, 1L, REPO_A);
        seedStar(dao, 1L, REPO_B);
        seedStar(dao, 2L, REPO_A);

        assertThat(dao.listGitRepoIdsByAccount(1L)).containsExactlyInAnyOrder(REPO_A, REPO_B);
        assertThat(dao.listGitRepoIdsByAccount(2L)).containsExactly(REPO_A);
        assertThat(dao.listGitRepoIdsByAccount(3L)).isEmpty();
    }

    @Test
    void insertIfAbsentKeepsTheExistingStar(GitRepoStarDao dao) {
        seedStar(dao, 1L, REPO_A);

        dao.insertIfAbsent(1L, REPO_A);

        assertThat(dao.listAll()).hasSize(1);
        assertThat(dao.listGitRepoIdsByAccount(1L)).containsExactly(REPO_A);
    }

    @Test
    void deleteByAccountAndRepoRemovesOnlyThatStar(GitRepoStarDao dao) {
        seedStar(dao, 1L, REPO_A);
        seedStar(dao, 1L, REPO_B);
        seedStar(dao, 2L, REPO_A);

        dao.deleteByAccountAndRepo(1L, REPO_A);

        assertThat(dao.listGitRepoIdsByAccount(1L)).containsExactly(REPO_B);
        assertThat(dao.listGitRepoIdsByAccount(2L)).containsExactly(REPO_A);
    }
}
