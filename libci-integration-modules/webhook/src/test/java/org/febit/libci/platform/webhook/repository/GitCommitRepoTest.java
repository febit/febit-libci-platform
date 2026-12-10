/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.webhook.repository;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.domain.git.event.Commit;
import org.febit.libci.platform.common.domain.git.event.CommitAuthor;
import org.febit.libci.platform.test.db.RealPostgresTest;
import org.febit.libci.platform.webhook.repository.dao.GitCommitDao;

import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

@RealPostgresTest
class GitCommitRepoTest {

    private static final Long REPO = 9101L;
    private static final String SHA = "0123456789abcdef0123456789abcdef01234567";

    private static Commit commit(
            @Nullable CommitAuthor author,
            @Nullable CommitAuthor committer,
            @Nullable List<String> added,
            @Nullable List<String> removed,
            @Nullable List<String> modified
    ) {
        return Commit.builder()
                .id(SHA)
                .message("  subject line  \n\nbody")
                .author(author)
                .committer(committer)
                .timestamp(Instant.parse("2026-01-01T00:00:00Z"))
                .added(added)
                .removed(removed)
                .modified(modified)
                .build();
    }

    private static Commit commit(CommitAuthor author, CommitAuthor committer) {
        return commit(author, committer, List.of("a", "b"), List.of("c"), List.of("d", "e", "f"));
    }

    @Test
    void upsertMapsThePayloadOntoTheDenormalizedRow(GitCommitDao dao) {
        var repo = new GitCommitRepo(dao);
        var alice = new CommitAuthor("alice", "alice@example.com", "alice");
        var bob = new CommitAuthor("bob", "bob@example.com", "bob");

        repo.upsert(REPO, commit(alice, bob));

        var row = dao.listAll().getFirst();
        assertEquals(REPO, row.getRepoId());
        assertEquals(SHA, row.getSha());
        assertEquals(SHA.substring(0, 10), row.getShortSha());
        // Title is the trimmed first line; the message keeps the raw payload.
        assertEquals("subject line", row.getTitle());
        assertEquals("  subject line  \n\nbody", row.getMessage());
        assertEquals(Instant.parse("2026-01-01T00:00:00Z"), row.getAuthoredAt());
        assertEquals(Instant.parse("2026-01-01T00:00:00Z"), row.getCommittedAt());
    }

    @Test
    void committerIdentityFillsBothAuthorAndCommitterColumns(GitCommitDao dao) {
        var repo = new GitCommitRepo(dao);

        repo.upsert(REPO, commit(
                new CommitAuthor("alice", "alice@example.com", "alice"),
                new CommitAuthor("bob", "bob@example.com", "bob")));

        var row = dao.listAll().getFirst();
        assertEquals("bob", row.getAuthorName());
        assertEquals("bob@example.com", row.getAuthorEmail());
        assertEquals("bob", row.getCommitterName());
        assertEquals("bob@example.com", row.getCommitterEmail());
    }

    @Test
    void commitWithoutCommitterFallsBackToTheAuthorIdentity(GitCommitDao dao) {
        var repo = new GitCommitRepo(dao);

        repo.upsert(REPO, commit(new CommitAuthor("alice", "alice@example.com", "alice"), null));

        var row = dao.listAll().getFirst();
        assertEquals("alice", row.getAuthorName());
        assertEquals("alice", row.getCommitterName());
    }

    @Test
    void commitWithoutAnyIdentityLeavesTheIdentityColumnsNull(GitCommitDao dao) {
        var repo = new GitCommitRepo(dao);

        repo.upsert(REPO, commit(null, null));

        var row = dao.listAll().getFirst();
        assertNull(row.getAuthorName());
        assertNull(row.getCommitterName());
    }

    @Test
    void statsCountEveryProvidedChangeList(GitCommitDao dao) {
        var repo = new GitCommitRepo(dao);

        repo.upsert(REPO, commit(null, null, List.of("a", "b"), List.of("c"), List.of("d", "e", "f")));

        assertEquals(6, dao.listAll().getFirst().getStats().getFiles());
    }

    @Test
    void statsTreatMissingChangeListsAsZero(GitCommitDao dao) {
        var repo = new GitCommitRepo(dao);

        repo.upsert(REPO, commit(null, null, null, List.of("c"), List.of("d", "e")));

        assertEquals(3, dao.listAll().getFirst().getStats().getFiles());
    }
}
