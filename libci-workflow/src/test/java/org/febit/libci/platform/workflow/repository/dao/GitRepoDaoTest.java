/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.repository.dao;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.jmodel.po.GitRepoPO;
import org.febit.libci.platform.test.db.RealPostgresTest;
import org.febit.libci.platform.test.db.SeedData;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

@RealPostgresTest
class GitRepoDaoTest {

    private static final Long INSTANCE_ID = 9101L;

    private static GitRepoPO seed(GitRepoDao dao, String path, String deletedAt) {
        var json = """
                {"projectId": 1, "instanceId": %s, "path": "%s", "name": "%s"}
                """.formatted(INSTANCE_ID, path, path);
        if (deletedAt != null) {
            json = """
                    {"projectId": 1, "instanceId": %s, "path": "%s", "name": "%s",
                     "deletedAt": "%s", "deletedBy": "admin"}
                    """.formatted(INSTANCE_ID, path, path, deletedAt);
        }
        return SeedData.insertOne(dao, json);
    }

    @Test
    void findByIdHidesSoftDeletedRows(GitRepoDao dao) {
        var alive = seed(dao, "team/alive", null);
        var deleted = seed(dao, "team/deleted", "2026-01-01T00:00:00Z");

        assertEquals("team/alive", dao.findById(alive.getId()).getName());
        assertNull(dao.findById(deleted.getId()));
    }

    @Test
    void findByIdReturnsNullForUnknownId(GitRepoDao dao) {
        seed(dao, "team/alive", null);

        assertNull(dao.findById(9999L));
    }

    @Test
    void listByIdsReturnsOnlyRequestedAliveRows(GitRepoDao dao) {
        var alive = seed(dao, "team/alive", null);
        var deleted = seed(dao, "team/deleted", "2026-01-01T00:00:00Z");
        seed(dao, "team/other", null);

        assertThat(dao.listByIds(List.of(alive.getId())))
                .extracting(GitRepoPO::getName)
                .containsExactly("team/alive");
        assertThat(dao.listByIds(List.of(alive.getId(), deleted.getId())))
                .extracting(GitRepoPO::getName)
                .containsExactly("team/alive");
        assertThat(dao.listByIds(List.of())).isEmpty();
    }
}
