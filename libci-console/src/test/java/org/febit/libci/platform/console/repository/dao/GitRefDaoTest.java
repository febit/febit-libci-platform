/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository.dao;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.domain.git.GitRefKind;
import org.febit.libci.platform.console.model.ref.GitRefFilter;
import org.febit.libci.platform.jmodel.po.GitRefPO;
import org.febit.libci.platform.test.db.RealPostgresTest;
import org.febit.libci.platform.test.db.SeedData;

import static org.assertj.core.api.Assertions.assertThat;

@RealPostgresTest
class GitRefDaoTest {

    private static final Long REPO_A = 9101L;
    private static final Long REPO_B = 9102L;
    private static final int NO_LIMIT = Integer.MAX_VALUE;

    private static GitRefFilter filterOf(Long repoId) {
        var filter = new GitRefFilter();
        filter.setRepoId(repoId);
        return filter;
    }

    private static void seed(GitRefDao dao, Long repoId, GitRefKind kind, String name) {
        SeedData.insertOne(dao, """
                {"repoId": %s, "projectId": 1, "kind": "%s", "name": "%s", "commitSha": "0000000"}
                """.formatted(repoId, kind.name(), name));
    }

    @Test
    void listByOrdersByKindThenName(GitRefDao dao) {
        seed(dao, REPO_A, GitRefKind.TAG, "v1");
        seed(dao, REPO_A, GitRefKind.BRANCH, "main");
        seed(dao, REPO_A, GitRefKind.BRANCH, "dev");

        assertThat(dao.listBy(filterOf(REPO_A), NO_LIMIT))
                .extracting(GitRefPO::getName)
                .containsExactly("dev", "main", "v1");
    }

    @Test
    void listByScopesToRepo(GitRefDao dao) {
        seed(dao, REPO_A, GitRefKind.BRANCH, "a");
        seed(dao, REPO_B, GitRefKind.BRANCH, "b");

        assertThat(dao.listBy(filterOf(REPO_A), NO_LIMIT)).extracting(GitRefPO::getName).containsExactly("a");
        assertThat(dao.listBy(filterOf(REPO_B), NO_LIMIT)).extracting(GitRefPO::getName).containsExactly("b");
    }

    @Test
    void listByFiltersByKindOnlyWhenGiven(GitRefDao dao) {
        seed(dao, REPO_A, GitRefKind.TAG, "v1");
        seed(dao, REPO_A, GitRefKind.BRANCH, "main");

        var filter = filterOf(REPO_A);
        filter.setKind(GitRefKind.TAG);
        assertThat(dao.listBy(filter, NO_LIMIT)).extracting(GitRefPO::getName).containsExactly("v1");

        filter.setKind(null);
        assertThat(dao.listBy(filter, NO_LIMIT)).hasSize(2);
    }

    @Test
    void listBySearchesNameCaseInsensitively(GitRefDao dao) {
        seed(dao, REPO_A, GitRefKind.BRANCH, "Feature/Login");
        seed(dao, REPO_A, GitRefKind.BRANCH, "main");

        var filter = filterOf(REPO_A);
        filter.setQ("  LOGIN  ");
        assertThat(dao.listBy(filter, NO_LIMIT)).extracting(GitRefPO::getName).containsExactly("Feature/Login");

        filter.setQ("   ");
        assertThat(dao.listBy(filter, NO_LIMIT)).hasSize(2);
    }

    @Test
    void listByAppliesLimit(GitRefDao dao) {
        seed(dao, REPO_A, GitRefKind.BRANCH, "a");
        seed(dao, REPO_A, GitRefKind.BRANCH, "b");
        seed(dao, REPO_A, GitRefKind.BRANCH, "c");

        assertThat(dao.listBy(filterOf(REPO_A), 2))
                .extracting(GitRefPO::getName)
                .containsExactly("a", "b");
    }
}
