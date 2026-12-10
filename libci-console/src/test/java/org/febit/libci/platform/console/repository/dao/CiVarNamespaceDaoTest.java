/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository.dao;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.auth.Auths;
import org.febit.libci.platform.jmodel.po.CiVarNamespacePO;
import org.febit.libci.platform.test.db.RealPostgresTest;
import org.febit.libci.platform.test.db.SeedData;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Soft-deleted rows are invisible to every lookup, existence check and write; a {@code null} update argument leaves
 * that column untouched.
 */
@RealPostgresTest
class CiVarNamespaceDaoTest {

    private static CiVarNamespacePO seed(CiVarNamespaceDao dao, long projectId, String name) {
        return SeedData.insertOne(dao, """
                {"projectId": %d, "name": "%s"}
                """.formatted(projectId, name));
    }

    private static CiVarNamespacePO seedDeleted(CiVarNamespaceDao dao, long projectId, String name) {
        return SeedData.insertOne(dao, """
                {"projectId": %d, "name": "%s", "deletedAt": "2026-01-01T00:00:00Z"}
                """.formatted(projectId, name));
    }

    @Test
    void findByProjectAndNameScopesToBothAndSkipsDeleted(CiVarNamespaceDao dao) {
        var po = seed(dao, 1L, "prod");
        seed(dao, 2L, "prod");
        seedDeleted(dao, 1L, "old");

        assertEquals(po.getId(), dao.findByProjectAndName(1L, "prod").getId());
        assertEquals(2L, dao.findByProjectAndName(2L, "prod").getProjectId());

        assertNull(dao.findByProjectAndName(1L, "old"));
        assertNull(dao.findByProjectAndName(1L, "nope"));
    }

    @Test
    void existsByProjectAndNameHonoursExcludeId(CiVarNamespaceDao dao) {
        var po = seed(dao, 1L, "prod");
        seedDeleted(dao, 1L, "old");

        assertTrue(dao.existsByProjectAndName(1L, "prod", null));
        assertFalse(dao.existsByProjectAndName(1L, "prod", po.getId()));
        assertFalse(dao.existsByProjectAndName(1L, "old", null));
        assertFalse(dao.existsByProjectAndName(1L, "nope", null));
    }

    @Test
    void updateBaseOnlyTouchesGivenColumns(CiVarNamespaceDao dao) {
        var po = seed(dao, 1L, "prod");

        assertEquals(1, dao.updateBase(po.getId(), "production", null, Auths.ADMIN));

        var after = dao.findById(po.getId());
        assertEquals("production", after.getName());
        assertEquals("", after.getDescription());
        assertEquals(Auths.ADMIN.identifier(), after.getUpdatedBy());
        assertNotNull(after.getUpdatedAt());

        assertEquals(1, dao.updateBase(po.getId(), "prod-2", "main namespace", Auths.ADMIN));
        var both = dao.findById(po.getId());
        assertEquals("prod-2", both.getName());
        assertEquals("main namespace", both.getDescription());
    }

    @Test
    void updateBaseKeepsTheNameWhenOmitted(CiVarNamespaceDao dao) {
        var po = seed(dao, 1L, "prod");

        assertEquals(1, dao.updateBase(po.getId(), null, "desc", Auths.ADMIN));

        var after = dao.findById(po.getId());
        assertEquals("prod", after.getName());
        assertEquals("desc", after.getDescription());
    }

    @Test
    void updatePolicyOnlyTouchesGivenColumns(CiVarNamespaceDao dao) {
        var po = seed(dao, 1L, "prod");

        assertEquals(1, dao.updatePolicy(po.getId(), "production", true, null, null, Auths.ADMIN));

        var after = dao.findById(po.getId());
        assertEquals("production", after.getTier());
        assertTrue(after.getProtected());
        assertFalse(after.getRequireApproval());
        assertNull(after.getAutoStopAt());

        var autoStopAt = Instant.parse("2026-02-01T00:00:00Z");
        assertEquals(1, dao.updatePolicy(po.getId(), "staging", false, true, autoStopAt, Auths.ADMIN));

        var all = dao.findById(po.getId());
        assertEquals("staging", all.getTier());
        assertFalse(all.getProtected());
        assertTrue(all.getRequireApproval());
        assertEquals(autoStopAt, all.getAutoStopAt());
    }

    @Test
    void updatePolicyKeepsTheTierWhenOmitted(CiVarNamespaceDao dao) {
        var po = seed(dao, 1L, "prod");

        assertEquals(1, dao.updatePolicy(po.getId(), null, null, null, null, Auths.ADMIN));

        var after = dao.findById(po.getId());
        assertEquals("other", after.getTier());
        assertFalse(after.getProtected());
    }

    @Test
    void updatesOnSoftDeletedRowWriteNothing(CiVarNamespaceDao dao) {
        var deleted = seedDeleted(dao, 1L, "old");

        assertThat(dao.updateBase(deleted.getId(), "x", null, Auths.ADMIN)).isZero();
        assertThat(dao.updatePolicy(deleted.getId(), "x", null, null, null, Auths.ADMIN)).isZero();
    }

    @Test
    void deleteByIdIsSoftAndIdempotent(CiVarNamespaceDao dao) {
        var po = seed(dao, 1L, "prod");

        assertEquals(1, dao.deleteById(po.getId(), Auths.ADMIN));

        var after = dao.findById(po.getId());
        assertNotNull(after.getDeletedAt());
        assertEquals(Auths.ADMIN.identifier(), after.getDeletedBy());
        assertNull(dao.findByProjectAndName(1L, "prod"));

        assertThat(dao.deleteById(po.getId(), Auths.ADMIN)).isZero();
    }
}
