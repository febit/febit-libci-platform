/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.webhook.repository.dao;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.domain.git.GitRefKind;
import org.febit.libci.platform.jmodel.po.GitRefPO;
import org.febit.libci.platform.test.db.RealPostgresTest;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * {@code (repo_id, kind, name)} is the upsert key: pushes refresh the commit snapshot, creation time survives.
 */
@RealPostgresTest
class GitRefDaoTest {

    private static final Long REPO_A = 9101L;
    private static final Long REPO_B = 9102L;

    private static GitRefPO ref(Long repoId, GitRefKind kind, String name, String sha, String title) {
        var po = new GitRefPO();
        po.setRepoId(repoId);
        po.setProjectId(1L);
        po.setKind(kind);
        po.setName(name);
        po.setCommitSha(sha);
        po.setCommitTitle(title);
        po.setCommitAuthor("alice");
        po.setCommittedAt(Instant.parse("2026-01-01T00:00:00Z"));
        return po;
    }

    @Test
    void firstUpsertInsertsTheRefWithAuditStamp(GitRefDao dao) {
        dao.upsert(ref(REPO_A, GitRefKind.BRANCH, "main", "aaaaaaa", "init"));

        var row = dao.listAll().getFirst();
        assertEquals(REPO_A, row.getRepoId());
        assertEquals(GitRefKind.BRANCH, row.getKind());
        assertEquals("main", row.getName());
        assertEquals("aaaaaaa", row.getCommitSha());
        assertEquals("init", row.getCommitTitle());
        assertEquals("alice", row.getCommitAuthor());
        assertNotNull(row.getCreatedAt());
        assertNotNull(row.getLastSeenAt());
    }

    @Test
    void secondUpsertRefreshesTheCommitSnapshotButKeepsCreatedAt(GitRefDao dao) {
        dao.upsert(ref(REPO_A, GitRefKind.BRANCH, "main", "aaaaaaa", "first"));
        var first = dao.listAll().getFirst();

        var pushed = ref(REPO_A, GitRefKind.BRANCH, "main", "bbbbbbb", "second");
        pushed.setCommitAuthor("bob");
        pushed.setCommittedAt(Instant.parse("2026-01-02T00:00:00Z"));
        dao.upsert(pushed);

        var rows = dao.listAll();
        assertEquals(1, rows.size());
        var row = rows.getFirst();
        assertEquals("bbbbbbb", row.getCommitSha());
        assertEquals("second", row.getCommitTitle());
        assertEquals("bob", row.getCommitAuthor());
        assertEquals(Instant.parse("2026-01-02T00:00:00Z"), row.getCommittedAt());
        assertEquals(first.getCreatedAt(), row.getCreatedAt());
        assertFalse(row.getLastSeenAt().isBefore(first.getCreatedAt()));
        assertFalse(row.getUpdatedAt().isBefore(first.getCreatedAt()));
    }

    @Test
    void upsertKeysOnRepoKindAndNameTogether(GitRefDao dao) {
        dao.upsert(ref(REPO_A, GitRefKind.BRANCH, "main", "aaaaaaa", "branch"));
        dao.upsert(ref(REPO_A, GitRefKind.TAG, "main", "bbbbbbb", "tag"));
        dao.upsert(ref(REPO_B, GitRefKind.BRANCH, "main", "ccccccc", "other-repo"));

        assertThat(dao.listAll())
                .extracting(GitRefPO::getCommitTitle)
                .containsExactlyInAnyOrder("branch", "tag", "other-repo");
    }

    @Test
    void deleteRefRemovesOnlyTheExactMatch(GitRefDao dao) {
        dao.upsert(ref(REPO_A, GitRefKind.BRANCH, "main", "aaaaaaa", "keep-target"));
        dao.upsert(ref(REPO_A, GitRefKind.BRANCH, "dev", "bbbbbbb", "keep-name"));
        dao.upsert(ref(REPO_A, GitRefKind.TAG, "main", "ccccccc", "keep-kind"));
        dao.upsert(ref(REPO_B, GitRefKind.BRANCH, "main", "ddddddd", "keep-repo"));

        dao.deleteRef(REPO_A, GitRefKind.BRANCH, "main");

        assertThat(dao.listAll())
                .extracting(GitRefPO::getCommitTitle)
                .containsExactlyInAnyOrder("keep-name", "keep-kind", "keep-repo");

        dao.deleteRef(REPO_A, GitRefKind.BRANCH, "gone");
        assertThat(dao.listAll()).hasSize(3);
    }

    @Test
    void deleteRefIsNoopOnUnknownRef(GitRefDao dao) {
        dao.deleteRef(REPO_A, GitRefKind.BRANCH, "main");
        assertThat(dao.listAll()).isEmpty();
    }
}
