/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.webhook.model.gitea;

import org.junit.jupiter.api.Test;
import org.tabletest.junit.TableTest;

import org.febit.libci.platform.common.domain.git.event.RepoVisibility;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class GiteaEventConversionTest {

    private static final Instant TIMESTAMP = Instant.parse("2026-01-01T00:00:00Z");

    private static GiteaCommitUser commitUser(String username) {
        return GiteaCommitUser.builder()
                .name("Alice")
                .email("alice@example.com")
                .username(username)
                .build();
    }

    @Test
    void repositoryCarriesItsDisplayFieldsAndTakesThePlatformId() {
        var payload = GiteaRepository.builder()
                .id(9L)
                .name("repo")
                .fullName("group/repo")
                .private_(true)
                .htmlUrl("https://git.example.com/group/repo")
                .defaultBranch("main")
                .description("demo")
                .build();

        var repository = payload.toRepository(9101L);

        // The payload's native id must never reach an event: the platform id is the only identity downstream.
        assertEquals(9101L, repository.id());
        assertEquals("group/repo", repository.fullPath());
        assertEquals("repo", repository.name());
        assertEquals("https://git.example.com/group/repo", repository.url());
        assertEquals("main", repository.defaultBranch());
        assertEquals("demo", repository.description());
        assertEquals(RepoVisibility.PRIVATE, repository.visibility());
    }

    @TableTest("""
        Scenario | private_ | expectVisibility
        private  | true     | PRIVATE
        public   | false    | PUBLIC
        """)
    void mapsVisibilityFromThePrivateFlag(boolean private_, RepoVisibility expectVisibility) {
        var payload = GiteaRepository.builder()
                .id(9L)
                .name("repo")
                .fullName("group/repo")
                .private_(private_)
                .build();

        assertEquals(expectVisibility, payload.toRepository(9101L).visibility());
    }

    @Test
    void userBecomesAnActor() {
        var payload = GiteaUser.builder()
                .id(1L)
                .login("alice")
                .fullName("Alice")
                .email("alice@example.com")
                .avatarUrl("https://git.example.com/avatars/1")
                .htmlUrl("https://git.example.com/alice")
                .build();

        var actor = payload.toActor();

        assertEquals(1L, actor.id());
        assertEquals("alice", actor.login());
        assertEquals("Alice", actor.name());
        assertEquals("alice@example.com", actor.email());
        assertEquals("https://git.example.com/avatars/1", actor.avatarUrl());
        assertEquals("https://git.example.com/alice", actor.url());
    }

    @Test
    void commitCarriesItsAuthorCommitterAndFileStats() {
        var payload = GiteaCommit.builder()
                .id("sha")
                .message("subject\n\nbody")
                .url("https://git.example.com/group/repo/commit/sha")
                .author(commitUser("alice"))
                .committer(commitUser("bob"))
                .added(List.of("a.txt"))
                .removed(List.of("b.txt"))
                .modified(List.of("c.txt"))
                .timestamp(TIMESTAMP)
                .build();

        var commit = payload.toCommit();

        assertEquals("sha", commit.id());
        assertEquals("subject\n\nbody", commit.message());
        assertEquals("https://git.example.com/group/repo/commit/sha", commit.url());
        assertEquals(TIMESTAMP, commit.timestamp());
        assertEquals(List.of("a.txt"), commit.added());
        assertEquals(List.of("b.txt"), commit.removed());
        assertEquals(List.of("c.txt"), commit.modified());
        assertEquals("alice", commit.author().username());
        assertEquals("bob", commit.committer().username());
    }

    /**
     * Gitea leaves both users out on some commits: the event must carry nulls, not a half-filled author.
     */
    @Test
    void commitToleratesAMissingAuthorAndCommitter() {
        var payload = GiteaCommit.builder()
                .id("sha")
                .message("subject")
                .url("https://git.example.com/group/repo/commit/sha")
                .timestamp(TIMESTAMP)
                .build();

        var commit = payload.toCommit();

        assertNull(commit.author());
        assertNull(commit.committer());
    }

    @Test
    void commitUserBecomesACommitAuthor() {
        var author = commitUser("alice").toCommitAuthor();

        assertEquals("Alice", author.name());
        assertEquals("alice@example.com", author.email());
        assertEquals("alice", author.username());
    }
}
