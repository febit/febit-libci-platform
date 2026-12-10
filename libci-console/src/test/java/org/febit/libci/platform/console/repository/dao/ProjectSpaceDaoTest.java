/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository.dao;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.auth.Auths;
import org.febit.libci.platform.common.domain.access.Visibility;
import org.febit.libci.platform.common.domain.avatar.AvatarImageFormat;
import org.febit.libci.platform.common.domain.avatar.AvatarMeta;
import org.febit.libci.platform.jmodel.po.ProjectSpacePO;
import org.febit.libci.platform.test.db.RealPostgresTest;
import org.febit.libci.platform.test.db.SeedData;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

@RealPostgresTest
class ProjectSpaceDaoTest {

    private static final long MISSING_ID = 999L;

    private static AvatarMeta avatar(int size) {
        return AvatarMeta.uploaded(AvatarImageFormat.PNG, size, size);
    }

    private static Long seed(ProjectSpaceDao dao, String name, String fullPath) {
        return SeedData.insertOne(dao, """
                {"name": "%s", "path": "%s", "fullPath": "%s"}
                """.formatted(name, name, fullPath)).getId();
    }

    @Test
    void listSubtreeIdsResolvesSelfAndDescendants(ProjectSpaceDao dao) {
        var rows = SeedData.insertAll(dao, """
                [{"name": "team", "path": "team", "fullPath": "team"},
                 {"name": "team/sub", "path": "team/sub", "fullPath": "team/sub"},
                 {"name": "team/sub/deep", "path": "team/sub/deep", "fullPath": "team/sub/deep"},
                 {"name": "other", "path": "other", "fullPath": "other"}]
                """);

        assertThat(dao.listSubtreeIds("team")).hasSize(3);
        assertThat(dao.listSubtreeIds("team/sub")).hasSize(2);
        assertThat(dao.listSubtreeIds("nope")).isEmpty();

        var deep = rows.get(2);
        dao.deleteById(deep.getId(), Auths.SYSTEM);
        assertThat(dao.listSubtreeIds("team")).hasSize(2);
    }

    @Test
    void listSubtreeIdsDoesNotMatchSiblingPrefix(ProjectSpaceDao dao) {
        seed(dao, "team", "team");
        seed(dao, "team-a", "team-a");

        assertThat(dao.listSubtreeIds("team")).hasSize(1);
    }

    @Test
    void findByIdFullPathAndNameResolveTheAliveRow(ProjectSpaceDao dao) {
        var id = seed(dao, "team", "team");

        assertEquals(id, dao.findById(id).getId());
        assertEquals(id, dao.findByFullPath("team").getId());
        assertEquals("team", dao.findNameById(id));

        assertNull(dao.findById(MISSING_ID));
        assertNull(dao.findByFullPath("nope"));
        assertNull(dao.findNameById(MISSING_ID));
    }

    @Test
    void listByIdsBatchesAndShortCircuitsOnEmpty(ProjectSpaceDao dao) {
        var first = seed(dao, "a", "a");
        var second = seed(dao, "b", "b");
        seed(dao, "c", "c");

        assertThat(dao.listByIds(List.of(first, second))).hasSize(2);
        assertThat(dao.listByIds(List.of())).isEmpty();
    }

    @Test
    void listActiveReturnsEveryAliveRow(ProjectSpaceDao dao) {
        var first = seed(dao, "a", "a");
        var second = seed(dao, "b", "b");
        var deleted = seed(dao, "c", "c");
        dao.deleteById(deleted, Auths.SYSTEM);

        assertThat(dao.listActive())
                .extracting(ProjectSpacePO::getId)
                .containsExactlyInAnyOrder(first, second);
    }

    @Test
    void deleteByIdHidesRowEverywhere(ProjectSpaceDao dao) {
        var id = seed(dao, "s", "s");
        assertEquals("s", dao.findNameById(id));

        assertEquals(1, dao.deleteById(id, Auths.SYSTEM));

        assertNull(dao.findById(id));
        assertNull(dao.findByFullPath("s"));
        assertNull(dao.findNameById(id));
        assertThat(dao.listByIds(List.of(id))).isEmpty();
    }

    @Test
    void deleteByIdIsIdempotent(ProjectSpaceDao dao) {
        var id = seed(dao, "s", "s");

        assertEquals(1, dao.deleteById(id, Auths.SYSTEM));
        assertThat(dao.deleteById(id, Auths.SYSTEM)).isZero();
        assertThat(dao.deleteById(MISSING_ID, Auths.SYSTEM)).isZero();
    }

    @Test
    void deleteByIdsSkipsAlreadyDeletedAndEmptyInput(ProjectSpaceDao dao) {
        var first = seed(dao, "a", "a");
        var second = seed(dao, "b", "b");
        var already = seed(dao, "c", "c");
        dao.deleteById(already, Auths.SYSTEM);

        assertEquals(2, dao.deleteByIds(List.of(first, second, already), Auths.SYSTEM));
        assertThat(dao.deleteByIds(List.of(), Auths.SYSTEM)).isZero();
    }

    @Test
    void existsByParentIdAndPathSkipsExcludedId(ProjectSpaceDao dao) {
        var id = seed(dao, "child", "child");
        var parentId = dao.findById(id).getParentId();

        assertTrue(dao.existsByParentIdAndPath(parentId, "child", null));
        assertFalse(dao.existsByParentIdAndPath(parentId, "child", id));
        assertTrue(dao.existsByParentIdAndPath(parentId, "child", id + 1));
        assertFalse(dao.existsByParentIdAndPath(parentId, "missing", null));
    }

    @Test
    void existsByParentIdAndPathSkipsSoftDeletedRow(ProjectSpaceDao dao) {
        var id = seed(dao, "child", "child");
        var parentId = dao.findById(id).getParentId();
        dao.deleteById(id, Auths.SYSTEM);

        assertFalse(dao.existsByParentIdAndPath(parentId, "child", null));
    }

    @Test
    void updateBaseOnlyTouchesGivenColumns(ProjectSpaceDao dao) {
        var id = seed(dao, "team", "team");

        assertEquals(1, dao.updateBase(id, "renamed", null, Auths.SYSTEM));

        var after = dao.findById(id);
        assertEquals("renamed", after.getName());
        assertEquals("", after.getDescription());
        assertEquals(Auths.SYSTEM.identifier(), after.getUpdatedBy());
        assertNotNull(after.getUpdatedAt());
    }

    @Test
    void updateBaseKeepsTheNameWhenOmitted(ProjectSpaceDao dao) {
        var id = seed(dao, "team", "team");

        assertEquals(1, dao.updateBase(id, null, "desc", Auths.SYSTEM));

        var after = dao.findById(id);
        assertEquals("team", after.getName());
        assertEquals("desc", after.getDescription());
    }

    @Test
    void updatePathAndParentsWriteThrough(ProjectSpaceDao dao) {
        var id = seed(dao, "team", "team");

        assertEquals(1, dao.updatePath(id, "squad", Auths.SYSTEM));
        assertEquals(1, dao.updateParentId(id, 7L, Auths.SYSTEM));
        assertEquals(1, dao.updateParentIds(id, new Long[]{1L, 7L}, Auths.SYSTEM));

        var after = dao.findById(id);
        assertEquals("squad", after.getPath());
        assertEquals(7L, after.getParentId());
        assertThat(after.getParentIds()).containsExactly(1L, 7L);
    }

    @Test
    void updateStructureRewritesDerivedColumns(ProjectSpaceDao dao) {
        var id = seed(dao, "team/old", "team/old");

        assertEquals(1, dao.updateStructure(id, "team/new", new Long[]{1L, 2L}, Auths.SYSTEM));

        var after = dao.findById(id);
        assertEquals("team/new", after.getFullPath());
        assertThat(after.getParentIds()).containsExactly(1L, 2L);
        assertNull(dao.findByFullPath("team/old"));
        assertNotNull(dao.findByFullPath("team/new"));
    }

    @Test
    void updateVisibilityWritesTheEnum(ProjectSpaceDao dao) {
        var id = seed(dao, "team", "team");
        assertEquals(Visibility.PRIVATE, dao.findById(id).getVisibility());

        assertEquals(1, dao.updateVisibility(id, Visibility.INTERNAL, Auths.SYSTEM));

        assertEquals(Visibility.INTERNAL, dao.findById(id).getVisibility());
    }

    @Test
    void avatarRevisionFollowsAppliedAndDeletedScheme(ProjectSpaceDao dao) {
        var id = seed(dao, "team", "team");
        assertEquals(0, dao.getAvatarRevision(id));
        assertNull(dao.getAvatarMeta(id));

        assertEquals(1, dao.replaceAvatar(id, avatar(64), Auths.SYSTEM));
        assertEquals(1, dao.getAvatarRevision(id));
        assertNotNull(dao.getAvatarMeta(id));

        assertEquals(1, dao.updateAvatarMeta(id, avatar(32), Auths.SYSTEM));
        assertEquals(1, dao.getAvatarRevision(id));

        assertEquals(1, dao.resetAvatar(id, Auths.SYSTEM));
        assertEquals(-2, dao.getAvatarRevision(id));
        assertNull(dao.getAvatarMeta(id));
    }

    @Test
    void writesOnSoftDeletedOrMissingRowAreNoop(ProjectSpaceDao dao) {
        var id = seed(dao, "gone", "gone");
        assertEquals(1, dao.deleteById(id, Auths.SYSTEM));

        assertThat(dao.updateBase(id, "x", "y", Auths.SYSTEM)).isZero();
        assertThat(dao.updatePath(id, "x", Auths.SYSTEM)).isZero();
        assertThat(dao.updateParentId(id, 1L, Auths.SYSTEM)).isZero();
        assertThat(dao.updateParentIds(id, new Long[]{1L}, Auths.SYSTEM)).isZero();
        assertThat(dao.updateStructure(id, "x", new Long[]{1L}, Auths.SYSTEM)).isZero();
        assertThat(dao.updateVisibility(id, Visibility.PUBLIC, Auths.SYSTEM)).isZero();
        assertThat(dao.replaceAvatar(id, avatar(64), Auths.SYSTEM)).isZero();
        assertThat(dao.updateAvatarMeta(id, avatar(64), Auths.SYSTEM)).isZero();
        assertThat(dao.resetAvatar(id, Auths.SYSTEM)).isZero();

        assertThat(dao.updateBase(MISSING_ID, "x", null, Auths.SYSTEM)).isZero();
    }
}
