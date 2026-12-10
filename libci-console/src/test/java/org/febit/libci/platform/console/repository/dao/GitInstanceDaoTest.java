/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository.dao;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.auth.Auths;
import org.febit.libci.platform.common.domain.git.GitInstanceKind;
import org.febit.libci.platform.jmodel.po.GitInstancePO;
import org.febit.libci.platform.test.db.RealPostgresTest;
import org.febit.libci.platform.test.db.SeedData;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Soft-deleted instances (non-null {@code deleted_at}) are invisible to lookups and writes.
 */
@RealPostgresTest
class GitInstanceDaoTest {

    private static GitInstancePO seedAlive(GitInstanceDao dao) {
        return SeedData.insertOne(dao, """
                {"slug": "gh", "name": "GitHub", "kind": "GITHUB"}
                """);
    }

    private static GitInstancePO seedSoftDeleted(GitInstanceDao dao) {
        var po = new GitInstancePO();
        po.setSlug("gh-old");
        po.setName("GitHub (old)");
        po.setKind(GitInstanceKind.GITHUB);
        po.setDeletedAt(Instant.now());
        po.setDeletedBy(Auths.ADMIN.identifier());
        SeedData.insert(dao, po);
        return po;
    }

    @Test
    void findByIdAndListByIdsSkipSoftDeletedRows(GitInstanceDao dao) {
        var alive = seedAlive(dao);
        var deleted = seedSoftDeleted(dao);

        assertEquals(alive.getId(), dao.findById(alive.getId()).getId());
        assertThat(dao.listByIds(List.of(alive.getId(), deleted.getId())))
                .extracting(GitInstancePO::getId)
                .containsExactly(alive.getId());

        assertNull(dao.findById(deleted.getId()));
        assertThat(dao.listByIds(List.of())).isEmpty();
    }

    @Test
    void updateEnabledFlipsTheFlagAndRecordsAudit(GitInstanceDao dao) {
        var po = seedAlive(dao);

        assertTrue(dao.updateEnabled(po.getId(), true, Auths.ADMIN));

        var after = dao.findById(po.getId());
        assertTrue(after.getEnabled());
        assertEquals(Auths.ADMIN.identifier(), after.getUpdatedBy());
        assertNotNull(after.getUpdatedAt());
    }

    @Test
    void updateEnabledReportsNothingWrittenForSoftDeletedOrMissingRow(GitInstanceDao dao) {
        var deleted = seedSoftDeleted(dao);

        assertFalse(dao.updateEnabled(deleted.getId(), true, Auths.ADMIN));
        assertFalse(dao.updateEnabled(9999L, true, Auths.ADMIN));
    }
}
