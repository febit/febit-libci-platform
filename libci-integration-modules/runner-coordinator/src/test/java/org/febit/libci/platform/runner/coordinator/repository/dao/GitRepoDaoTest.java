/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.repository.dao;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.jmodel.po.GitRepoPO;
import org.febit.libci.platform.test.db.RealPostgresTest;
import org.febit.libci.platform.test.db.SeedData;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

@RealPostgresTest
class GitRepoDaoTest {

    private static final Long INSTANCE = 9101L;

    private static GitRepoPO seed(GitRepoDao dao, String path, String deletedAt) {
        return SeedData.insertOne(dao, """
                {"projectId": 1, "instanceId": "%s", "path": "%s", "name": "n-%s"%s}
                """.formatted(INSTANCE, path, path, deletedAt == null ? "" : ", \"deletedAt\": \"" + deletedAt + "\""));
    }

    @Test
    void findByIdReturnsTheLiveRow(GitRepoDao dao) {
        var alive = seed(dao, "/a", null);

        assertEquals(alive.getId(), dao.findById(alive.getId()).getId());
    }

    @Test
    void findByIdSkipsSoftDeletedRows(GitRepoDao dao) {
        var deleted = seed(dao, "/gone", "2026-01-01T00:00:00Z");

        assertNull(dao.findById(deleted.getId()));
    }

    @Test
    void findByIdMissesUnknownRepo(GitRepoDao dao) {
        assertNull(dao.findById(9999L));
    }
}
