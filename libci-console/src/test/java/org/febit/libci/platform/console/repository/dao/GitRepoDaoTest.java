/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository.dao;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.auth.Auths;
import org.febit.libci.platform.common.domain.git.GitRepoSourceAttrs;
import org.febit.libci.platform.jmodel.po.GitRepoPO;
import org.febit.libci.platform.test.db.RealPostgresTest;
import org.febit.libci.platform.test.db.SeedData;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Ownership is uniquely {@code instance_id + path}; the unique index excludes {@code project_id}, so another project
 * still blocks it.
 */
@RealPostgresTest
class GitRepoDaoTest {

    private static final Long INSTANCE = 9101L;
    private static final Long OTHER_INSTANCE = 9102L;

    private static GitRepoPO seed(GitRepoDao dao, long projectId, Long instanceId, String path, String name) {
        return SeedData.insertOne(dao, """
                {"projectId": %d, "instanceId": %s, "path": "%s", "name": %s}
                """.formatted(projectId, instanceId, path, name == null ? "null" : "\"" + name + "\""));
    }

    private static GitRepoPO seedDeleted(GitRepoDao dao, long projectId, Long instanceId, String path, String name) {
        return SeedData.insertOne(dao, """
                {"projectId": %d, "instanceId": %s, "path": "%s", "name": "%s",
                 "deletedAt": "2026-01-01T00:00:00Z"}
                """.formatted(projectId, instanceId, path, name));
    }

    @Test
    void findByIdAndListByIdsSkipSoftDeletedRows(GitRepoDao dao) {
        var alive = seed(dao, 1L, INSTANCE, "/a", "a");
        var deleted = seedDeleted(dao, 1L, INSTANCE, "/gone", "gone");

        assertEquals(alive.getId(), dao.findById(alive.getId()).getId());
        assertThat(dao.listByIds(List.of(alive.getId(), deleted.getId())))
                .extracting(GitRepoPO::getId)
                .containsExactly(alive.getId());

        assertNull(dao.findById(deleted.getId()));
        assertThat(dao.listByIds(List.of())).isEmpty();
    }

    @Test
    void findFieldByIdsSkipDeletedAndTolerateNullColumns(GitRepoDao dao) {
        var named = seed(dao, 1L, INSTANCE, "/a", "a");
        var unnamed = seed(dao, 1L, INSTANCE, "/b", null);
        var deleted = seedDeleted(dao, 1L, INSTANCE, "/gone", "gone");

        assertEquals(1L, dao.findProjectIdById(named.getId()));
        assertEquals("a", dao.findNameById(named.getId()));
        assertEquals("/a", dao.findPathById(named.getId()));

        assertNull(dao.findNameById(unnamed.getId()));
        assertNull(dao.findProjectIdById(deleted.getId()));
        assertNull(dao.findNameById(deleted.getId()));
        assertNull(dao.findPathById(deleted.getId()));
        assertNull(dao.findNameById(9999L));
    }

    @Test
    void existsByInstanceIdAndPathIsGlobalAcrossProjects(GitRepoDao dao) {
        var other = seed(dao, 2L, INSTANCE, "/x", "x");
        seedDeleted(dao, 1L, INSTANCE, "/gone", "gone");

        assertTrue(dao.existsByInstanceIdAndPath(INSTANCE, "/x", null));
        assertFalse(dao.existsByInstanceIdAndPath(INSTANCE, "/x", other.getId()));
        assertFalse(dao.existsByInstanceIdAndPath(INSTANCE, "/gone", null));
        assertFalse(dao.existsByInstanceIdAndPath(OTHER_INSTANCE, "/x", null));
    }

    @Test
    void updateBasicOnlyTouchesGivenColumns(GitRepoDao dao) {
        var po = seed(dao, 1L, INSTANCE, "/a", "a");

        assertEquals(1, dao.updateBasic(po.getId(), "renamed", null, "desc", null, Auths.ADMIN));

        var after = dao.findById(po.getId());
        assertEquals("renamed", after.getName());
        assertEquals("/a", after.getPath());
        assertEquals("desc", after.getDescription());
        assertNull(after.getCmdbUid());
        assertEquals(Auths.ADMIN.identifier(), after.getUpdatedBy());
        assertNotNull(after.getUpdatedAt());

        assertEquals(1, dao.updateBasic(po.getId(), "again", "/b", "desc-2", "cmdb-1", Auths.ADMIN));
        var all = dao.findById(po.getId());
        assertEquals("again", all.getName());
        assertEquals("/b", all.getPath());
        assertEquals("desc-2", all.getDescription());
        assertEquals("cmdb-1", all.getCmdbUid());
    }

    @Test
    void updateBasicKeepsTheNameWhenOmitted(GitRepoDao dao) {
        var po = seed(dao, 1L, INSTANCE, "/a", "a");

        assertEquals(1, dao.updateBasic(po.getId(), null, null, "desc", null, Auths.ADMIN));

        var after = dao.findById(po.getId());
        assertEquals("a", after.getName());
        assertEquals("desc", after.getDescription());
    }

    @Test
    void updateCloneUrlsReplacesAllColumns(GitRepoDao dao) {
        var po = seed(dao, 1L, INSTANCE, "/a", "a");

        assertEquals(1, dao.updateCloneUrls(po.getId(),
                "git@x:a.git", "http://x/a.git", "https://x/a.git", Auths.ADMIN));

        var set = dao.findById(po.getId());
        assertEquals("git@x:a.git", set.getUrlSsh());
        assertEquals("http://x/a.git", set.getUrlHttp());
        assertEquals("https://x/a.git", set.getUrlHttps());

        // Clearing a url (the edit form omits it) must persist: absent means "cleared", not "leave as is".
        assertEquals(1, dao.updateCloneUrls(po.getId(), null, "http://x/b.git", null, Auths.ADMIN));

        var cleared = dao.findById(po.getId());
        assertNull(cleared.getUrlSsh());
        assertEquals("http://x/b.git", cleared.getUrlHttp());
        assertNull(cleared.getUrlHttps());
    }

    @Test
    void updateSourceAttrsStoresJsonbRoundTrip(GitRepoDao dao) {
        var po = seed(dao, 1L, INSTANCE, "/a", "a");
        var attrs = new GitRepoSourceAttrs();
        attrs.setRepoId(42L);
        attrs.setNamespaceId(7L);
        attrs.setNamespacePath("group/sub");
        attrs.setHomeUrl("https://git.example.com");

        assertEquals(1, dao.updateSourceAttrs(po.getId(), attrs, Auths.ADMIN));

        var stored = dao.findById(po.getId()).getSourceAttrs();
        assertEquals(42L, stored.getRepoId());
        assertEquals(7L, stored.getNamespaceId());
        assertEquals("group/sub", stored.getNamespacePath());
        assertEquals("https://git.example.com", stored.getHomeUrl());
    }

    @Test
    void updateArchivedPersistsFlagAndClearsMetadataOnUnarchive(GitRepoDao dao) {
        var po = seed(dao, 1L, INSTANCE, "/a", "a");

        assertEquals(1, dao.updateArchived(po.getId(), true, Auths.ADMIN));

        var archived = dao.findById(po.getId());
        assertTrue(archived.getArchived());
        assertEquals(Auths.ADMIN.identifier(), archived.getArchivedBy());
        assertNotNull(archived.getArchivedAt());
        assertEquals(Auths.ADMIN.identifier(), archived.getUpdatedBy());
        assertNotNull(archived.getUpdatedAt());

        assertEquals(1, dao.updateArchived(po.getId(), false, Auths.ADMIN));

        var unarchived = dao.findById(po.getId());
        assertFalse(unarchived.getArchived());
        assertNull(unarchived.getArchivedBy());
        assertNull(unarchived.getArchivedAt());
        assertEquals(Auths.ADMIN.identifier(), unarchived.getUpdatedBy());
        assertNotNull(unarchived.getUpdatedAt());
    }

    @Test
    void updateArchivedUsesCurrentStateAsCasGuard(GitRepoDao dao) {
        var po = seed(dao, 1L, INSTANCE, "/cas", "cas");

        assertEquals(1, dao.updateArchived(po.getId(), true, Auths.ADMIN));
        assertEquals(0, dao.updateArchived(po.getId(), true, Auths.ADMIN));
        assertTrue(dao.findById(po.getId()).getArchived());

        assertEquals(1, dao.updateArchived(po.getId(), false, Auths.ADMIN));
        assertEquals(0, dao.updateArchived(po.getId(), false, Auths.ADMIN));
        assertFalse(dao.findById(po.getId()).getArchived());
    }

    @Test
    void writesOnSoftDeletedRowAreNoop(GitRepoDao dao) {
        var deleted = seedDeleted(dao, 1L, INSTANCE, "/gone", "gone");

        assertThat(dao.updateBasic(deleted.getId(), "x", null, null, null, Auths.ADMIN)).isZero();
        assertThat(dao.updateCloneUrls(deleted.getId(), "x", null, null, Auths.ADMIN)).isZero();
        assertThat(dao.updateSourceAttrs(deleted.getId(), new GitRepoSourceAttrs(), Auths.ADMIN)).isZero();
        assertThat(dao.updateArchived(deleted.getId(), true, Auths.ADMIN)).isZero();
    }

    @Test
    void deleteByIdIsSoftAndIdempotent(GitRepoDao dao) {
        var first = seed(dao, 1L, INSTANCE, "/a", "a");

        assertEquals(1, dao.deleteById(first.getId(), Auths.ADMIN));
        assertNull(dao.findById(first.getId()));
        assertThat(dao.deleteById(first.getId(), Auths.ADMIN)).isZero();
    }
}
