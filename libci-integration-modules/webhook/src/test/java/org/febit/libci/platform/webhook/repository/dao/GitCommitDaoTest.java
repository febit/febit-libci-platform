/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.webhook.repository.dao;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.jmodel.po.GitCommitPO;
import org.febit.libci.platform.test.db.RealPostgresTest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The conflict target is {@code (repo_id, sha)}: a replayed event keeps the row written first.
 */
@RealPostgresTest
class GitCommitDaoTest {

    private static final Long REPO_A = 9101L;
    private static final Long REPO_B = 9102L;

    private static GitCommitPO commit(Long repoId, String sha, String title) {
        var po = new GitCommitPO();
        po.setRepoId(repoId);
        po.setSha(sha);
        po.setShortSha(sha.substring(0, 3));
        po.setTitle(title);
        po.setMessage(title);
        return po;
    }

    @Test
    void upsertKeepsTheFirstRowForTheSameRepoAndSha(GitCommitDao dao) {
        dao.upsert(commit(REPO_A, "aaaaaa", "first"));
        dao.upsert(commit(REPO_A, "aaaaaa", "second"));

        var rows = dao.listAll();
        assertEquals(1, rows.size());
        assertEquals("first", rows.getFirst().getTitle());
    }

    @Test
    void upsertTreatsRepoAndShaAsTheOnlyConflictKey(GitCommitDao dao) {
        dao.upsert(commit(REPO_A, "aaaaaa", "a"));
        dao.upsert(commit(REPO_B, "aaaaaa", "b"));
        dao.upsert(commit(REPO_A, "bbbbbb", "c"));

        assertThat(dao.listAll())
                .extracting(GitCommitPO::getTitle)
                .containsExactlyInAnyOrder("a", "b", "c");
    }
}
