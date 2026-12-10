/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository.dao;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.auth.Auths;
import org.febit.libci.platform.common.domain.access.Visibility;
import org.febit.libci.platform.common.domain.avatar.AvatarCrop;
import org.febit.libci.platform.common.domain.avatar.AvatarImageFormat;
import org.febit.libci.platform.common.domain.avatar.AvatarMeta;
import org.febit.libci.platform.jmodel.po.ProjectPO;
import org.febit.libci.platform.test.db.RealPostgresTest;
import org.febit.libci.platform.test.db.SeedData;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

@RealPostgresTest
class ProjectDaoTest {

    @Test
    void insertWritesBackGeneratedId(ProjectDao dao) {
        var row = SeedData.insertOne(dao, """
                {"spaceId": 100, "rootSpaceId": 100, "name": "fw", "path": "fw", "fullPath": "g/fw"}
                """);

        assertNotNull(row.getId());
        assertTrue(dao.existsById(row.getId()));
        assertFalse(dao.existsById(row.getId() + 1));
    }

    @Test
    void deleteByIdHidesRowEverywhere(ProjectDao dao) {
        var id = SeedData.insertOne(dao, """
                {"spaceId": 1, "rootSpaceId": 1, "name": "soft", "path": "soft", "fullPath": "g/soft"}
                """).getId();

        assertEquals(1, dao.deleteById(id, Auths.SYSTEM));

        assertNull(dao.findById(id));
        assertNull(dao.findByFullPath("g/soft"));
        assertThat(dao.listByIds(List.of(id))).isEmpty();
        assertThat(dao.countBySpace(List.of(1L))).isZero();
        assertFalse(dao.existsBySpaceIdAndPath(1L, "soft", null));
    }

    @Test
    void deleteByIdIsIdempotent(ProjectDao dao) {
        var id = SeedData.insertOne(dao, """
                {"spaceId": 1, "rootSpaceId": 1, "name": "soft", "path": "soft", "fullPath": "g/soft"}
                """).getId();

        assertEquals(1, dao.deleteById(id, Auths.SYSTEM));
        assertThat(dao.deleteById(id, Auths.SYSTEM)).isZero();
    }

    @Test
    void deleteByIdsHidesEveryRow(ProjectDao dao) {
        var rows = SeedData.insertAll(dao, """
                [{"spaceId": 2, "rootSpaceId": 2, "name": "a", "path": "a", "fullPath": "g/a"},
                 {"spaceId": 2, "rootSpaceId": 2, "name": "b", "path": "b", "fullPath": "g/b"}]
                """);
        var ids = rows.stream().map(ProjectPO::getId).toList();

        assertEquals(2, dao.deleteByIds(ids, Auths.SYSTEM));
        assertThat(dao.listActiveBySpaceIds(List.of(2L))).isEmpty();
    }

    @Test
    void deleteByIdsOnEmptyInputIsNoop(ProjectDao dao) {
        assertThat(dao.deleteByIds(List.of(), Auths.SYSTEM)).isZero();
    }

    @Test
    void existsBySpaceIdAndPathSkipsExcludedId(ProjectDao dao) {
        var id = SeedData.insertOne(dao, """
                {"spaceId": 3, "rootSpaceId": 3, "name": "u", "path": "u", "fullPath": "g/u"}
                """).getId();

        assertTrue(dao.existsBySpaceIdAndPath(3L, "u", null));
        assertFalse(dao.existsBySpaceIdAndPath(3L, "u", id));
        assertTrue(dao.existsBySpaceIdAndPath(3L, "u", id + 1));
        assertFalse(dao.existsBySpaceIdAndPath(3L, "missing", null));
    }

    @Test
    void listActiveBySpaceIdsSkipsDeleted(ProjectDao dao) {
        var rows = SeedData.insertAll(dao, """
                [{"spaceId": 4, "rootSpaceId": 4, "name": "p1", "path": "p1", "fullPath": "g/p1"},
                 {"spaceId": 4, "rootSpaceId": 4, "name": "p2", "path": "p2", "fullPath": "g/p2"},
                 {"spaceId": 5, "rootSpaceId": 5, "name": "p3", "path": "p3", "fullPath": "g/p3"}]
                """);
        dao.deleteById(rows.getLast().getId(), Auths.SYSTEM);

        assertThat(dao.listActiveBySpaceIds(List.of(4L))).hasSize(2);
        assertThat(dao.listActiveBySpaceIds(List.of(5L))).isEmpty();
        assertThat(dao.listActiveBySpaceIds(List.of())).isEmpty();
    }

    @Test
    void countBySpaceSkipsDeleted(ProjectDao dao) {
        var rows = SeedData.insertAll(dao, """
                [{"spaceId": 4, "rootSpaceId": 4, "name": "p1", "path": "p1", "fullPath": "g/p1"},
                 {"spaceId": 5, "rootSpaceId": 5, "name": "p3", "path": "p3", "fullPath": "g/p3"}]
                """);
        dao.deleteById(rows.getLast().getId(), Auths.SYSTEM);

        assertEquals(1, dao.countBySpace(List.of(4L, 5L)));
        assertThat(dao.countBySpace(List.of())).isZero();
    }

    @Test
    void updatePathPersistsWithAudit(ProjectDao dao) {
        var id = SeedData.insertOne(dao, """
                {"spaceId": 6, "rootSpaceId": 6, "name": "old", "path": "old", "fullPath": "g/old"}
                """).getId();

        assertEquals(1, dao.updatePath(id, "new", "g/new", Auths.SYSTEM));

        var after = dao.findById(id);
        assertEquals("new", after.getPath());
        assertEquals("g/new", after.getFullPath());
        assertNotNull(after.getUpdatedAt());
        assertEquals(Auths.SYSTEM.identifier(), after.getUpdatedBy());
    }

    @Test
    void updateVisibilityPersistsWithAudit(ProjectDao dao) {
        var id = SeedData.insertOne(dao, """
                {"spaceId": 6, "rootSpaceId": 6, "name": "vis", "path": "vis", "fullPath": "g/vis"}
                """).getId();

        assertEquals(1, dao.updateVisibility(id, Visibility.PUBLIC, Auths.SYSTEM));

        var after = dao.findById(id);
        assertEquals(Visibility.PUBLIC, after.getVisibility());
        assertNotNull(after.getUpdatedAt());
        assertEquals(Auths.SYSTEM.identifier(), after.getUpdatedBy());
    }

    @Test
    void updateBaseKeepsOmittedFields(ProjectDao dao) {
        var id = SeedData.insertOne(dao, """
                {"spaceId": 7, "rootSpaceId": 7, "name": "base", "path": "base", "fullPath": "g/base"}
                """).getId();

        assertEquals(1, dao.updateBase(id, null, "desc-only", Auths.SYSTEM));

        var after = dao.findById(id);
        assertEquals("base", after.getName());
        assertEquals("desc-only", after.getDescription());
    }

    @Test
    void updateBaseKeepsTheDescriptionWhenOmitted(ProjectDao dao) {
        var id = SeedData.insertOne(dao, """
                {"spaceId": 7, "rootSpaceId": 7, "name": "base", "path": "base", "fullPath": "g/base"}
                """).getId();

        assertEquals(1, dao.updateBase(id, "renamed", null, Auths.SYSTEM));

        var after = dao.findById(id);
        assertEquals("renamed", after.getName());
        assertEquals("", after.getDescription());
    }

    @Test
    void avatarRevisionFollowsLifecycle(ProjectDao dao) {
        var id = SeedData.insertOne(dao, """
                {"spaceId": 8, "rootSpaceId": 8, "name": "av", "path": "av", "fullPath": "g/av"}
                """).getId();
        assertNull(dao.getAvatarMeta(id));
        assertThat(dao.getAvatarRevision(id)).isZero();

        var uploaded = AvatarMeta.uploaded(AvatarImageFormat.PNG, 64, 64);
        assertEquals(1, dao.replaceAvatar(id, uploaded, Auths.SYSTEM));
        assertEquals(1, dao.getAvatarRevision(id));
        assertEquals(uploaded, dao.getAvatarMeta(id));

        var applied = AvatarMeta.applied(new AvatarCrop(1, 2, 30, 30), AvatarImageFormat.JPEG, 32, 32);
        assertEquals(1, dao.updateAvatarMeta(id, applied, Auths.SYSTEM));
        assertEquals(applied, dao.getAvatarMeta(id));
        assertEquals(1, dao.getAvatarRevision(id));

        assertEquals(1, dao.resetAvatar(id, Auths.SYSTEM));
        assertNull(dao.getAvatarMeta(id));
        assertThat(dao.getAvatarRevision(id)).isNegative();
    }

    @Test
    void updateArchivedPersists(ProjectDao dao) {
        var id = SeedData.insertOne(dao, """
                {"spaceId": 9, "rootSpaceId": 9, "name": "arch", "path": "arch", "fullPath": "g/arch"}
                """).getId();

        assertEquals(1, dao.updateArchived(id, true, Auths.SYSTEM));
        assertTrue(dao.findById(id).getArchived());
    }

    @Test
    void readsReturnNullForMissingRow(ProjectDao dao) {
        assertNull(dao.findById(9_999_999L));
        assertNull(dao.findByFullPath("g/none"));
        assertNull(dao.getName(9_999_999L));
        assertNull(dao.getAvatarMeta(9_999_999L));
    }

    @Test
    void listByIdsBatchesAndShortCircuitsOnEmpty(ProjectDao dao) {
        var rows = SeedData.insertAll(dao, """
                [{"spaceId": 10, "rootSpaceId": 10, "name": "i1", "path": "i1", "fullPath": "g/i1"},
                 {"spaceId": 10, "rootSpaceId": 10, "name": "i2", "path": "i2", "fullPath": "g/i2"}]
                """);

        assertThat(dao.listByIds(List.of(rows.getFirst().getId()))).hasSize(1);
        assertThat(dao.listByIds(List.of())).isEmpty();
    }

    @Test
    void updateBaseWritesNameAndDescriptionTogether(ProjectDao dao) {
        var id = SeedData.insertOne(dao, """
                {"spaceId": 10, "rootSpaceId": 10, "name": "old", "path": "old", "fullPath": "g/o"}
                """).getId();

        assertEquals(1, dao.updateBase(id, "new", "fresh", Auths.SYSTEM));

        var after = dao.findById(id);
        assertEquals("new", after.getName());
        assertEquals("fresh", after.getDescription());
    }

    @Test
    void updateFullPathPersistsWithAudit(ProjectDao dao) {
        var id = SeedData.insertOne(dao, """
                {"spaceId": 10, "rootSpaceId": 10, "name": "mv", "path": "mv", "fullPath": "g/mv"}
                """).getId();

        assertEquals(1, dao.updateFullPath(id, "g2/mv", Auths.SYSTEM));

        var after = dao.findById(id);
        assertEquals("g2/mv", after.getFullPath());
        assertEquals(Auths.SYSTEM.identifier(), after.getUpdatedBy());
        assertNull(dao.findByFullPath("g/mv"));
    }
}
