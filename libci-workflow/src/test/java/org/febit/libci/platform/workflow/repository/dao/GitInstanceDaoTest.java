/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.repository.dao;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.auth.Auths;
import org.febit.libci.platform.common.domain.git.GitInstanceKind;
import org.febit.libci.platform.jmodel.po.GitInstancePO;
import org.febit.libci.platform.test.db.RealPostgresTest;
import org.febit.libci.platform.test.db.SeedData;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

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
    void findByIdResolvesTheAliveInstance(GitInstanceDao dao) {
        var po = seedAlive(dao);

        var found = dao.findById(po.getId());

        assertEquals("gh", found.getSlug());
        assertEquals(GitInstanceKind.GITHUB, found.getKind());
    }

    @Test
    void findByIdReturnsNullForSoftDeletedInstance(GitInstanceDao dao) {
        var deleted = seedSoftDeleted(dao);

        assertNull(dao.findById(deleted.getId()));
    }

    @Test
    void findByIdReturnsNullForUnknownId(GitInstanceDao dao) {
        seedAlive(dao);

        assertNull(dao.findById(9999L));
    }
}
