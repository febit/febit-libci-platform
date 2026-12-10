/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository.dao;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.auth.Auths;
import org.febit.libci.platform.common.domain.ci.ProtectedRef;
import org.febit.libci.platform.common.domain.git.event.GitEventKind;
import org.febit.libci.platform.console.model.git.GitWebhookFilter;
import org.febit.libci.platform.jmodel.po.GitWebhookPO;
import org.febit.libci.platform.test.db.RealPostgresTest;
import org.febit.libci.platform.test.db.SeedData;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

@RealPostgresTest
class GitWebhookDaoTest {

    private static final Long REPO = 9101L;

    private static GitWebhookPO seed(GitWebhookDao dao, String name) {
        return SeedData.insertOne(dao, """
                {"projectId": 1, "repoId": %s, "name": "%s"}
                """.formatted(REPO, name));
    }

    private static GitWebhookPO seedDeleted(GitWebhookDao dao) {
        return SeedData.insertOne(dao, """
                {"projectId": 1, "repoId": %s, "name": "gone", "deletedAt": "2026-01-01T00:00:00Z"}
                """.formatted(REPO));
    }

    @Test
    void findByIdSkipsSoftDeletedRows(GitWebhookDao dao) {
        var alive = seed(dao, "hook");
        var deleted = seedDeleted(dao);

        assertEquals(alive.getId(), dao.findById(alive.getId()).getId());

        assertNull(dao.findById(deleted.getId()));
        assertNull(dao.findById(999L));
    }

    @Test
    void updateEnabledAndTokenVersionWriteThrough(GitWebhookDao dao) {
        var po = seed(dao, "hook");

        assertTrue(dao.updateEnabled(po.getId(), false, Auths.ADMIN));
        assertFalse(dao.findById(po.getId()).getEnabled());

        assertEquals(1, dao.updateTokenVersion(po.getId()));
        assertEquals(1, dao.updateTokenVersion(po.getId()));
        assertEquals(2, dao.findById(po.getId()).getTokenVersion());
    }

    @Test
    void updateNameTreatsBlankAsNoName(GitWebhookDao dao) {
        var po = seed(dao, "hook");

        assertEquals(0, dao.updateName(po.getId(), null, Auths.ADMIN));
        assertEquals("hook", dao.findById(po.getId()).getName());

        assertEquals(1, dao.updateName(po.getId(), "  ", Auths.ADMIN));
        assertNull(dao.findById(po.getId()).getName());

        assertEquals(1, dao.updateName(po.getId(), "renamed", Auths.ADMIN));
        assertEquals("renamed", dao.findById(po.getId()).getName());
    }

    @Test
    void updateMatchingTouchesOnlyGivenLists(GitWebhookDao dao) {
        var po = seed(dao, "hook");

        assertEquals(1, dao.updateMatching(po.getId(),
                List.of(GitEventKind.PUSH, GitEventKind.TAG_CREATED), null, null, Auths.ADMIN));

        var after = dao.findById(po.getId());
        assertThat(after.getEvents()).containsExactly(GitEventKind.PUSH, GitEventKind.TAG_CREATED);
        assertThat(after.getRefsInclude()).isEmpty();

        var ref = new ProtectedRef();
        ref.setMatchType(ProtectedRef.MatchType.PREFIX);
        ref.setPattern("refs/heads/release");
        assertEquals(1, dao.updateMatching(po.getId(), null, List.of(ref), List.of(), Auths.ADMIN));

        var updated = dao.findById(po.getId());
        assertThat(updated.getRefsInclude())
                .extracting(ProtectedRef::getPattern)
                .containsExactly("refs/heads/release");
        assertThat(updated.getRefsExclude()).isEmpty();
        assertThat(updated.getEvents()).containsExactly(GitEventKind.PUSH, GitEventKind.TAG_CREATED);
    }

    @Test
    void writesOnSoftDeletedRowAreNoop(GitWebhookDao dao) {
        var deleted = seedDeleted(dao);

        assertFalse(dao.updateEnabled(deleted.getId(), true, Auths.ADMIN));
        assertThat(dao.updateTokenVersion(deleted.getId())).isZero();
        assertThat(dao.updateName(deleted.getId(), "x", Auths.ADMIN)).isZero();
        assertThat(dao.updateMatching(deleted.getId(), List.of(GitEventKind.PUSH), null, null, Auths.ADMIN))
                .isZero();
    }

    @Test
    void deleteByIdIsSoftAndIdempotent(GitWebhookDao dao) {
        var po = seed(dao, "hook");

        assertEquals(1, dao.deleteById(po.getId(), Auths.ADMIN));
        assertNull(dao.findById(po.getId()));

        assertThat(dao.deleteById(po.getId(), Auths.ADMIN)).isZero();
    }

    @Test
    void deleteByRepoIdSkipsOtherReposAndSoftDeletedRows(GitWebhookDao dao) {
        var first = seed(dao, "first");
        var second = seed(dao, "second");
        seedDeleted(dao);
        var other = SeedData.insertOne(dao, """
                {"projectId": 1, "repoId": 9999, "name": "other-repo"}
                """);

        assertEquals(2, dao.deleteByRepoId(REPO, Auths.ADMIN));
        assertNull(dao.findById(first.getId()));
        assertNull(dao.findById(second.getId()));
        assertNotNull(dao.findById(other.getId()));
        assertThat(dao.deleteByRepoId(REPO, Auths.ADMIN)).isZero();
    }

    @Test
    void listByOrdersByIdAndSkipsSoftDeleted(GitWebhookDao dao) {
        var first = seed(dao, "first");
        var second = seed(dao, "second");
        seedDeleted(dao);

        var form = new GitWebhookFilter();
        form.setRepoId(REPO);

        assertThat(dao.listAscBy(form))
                .extracting(GitWebhookPO::getId)
                .containsExactly(first.getId(), second.getId());
    }
}
