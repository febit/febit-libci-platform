/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.webhook.repository.dao;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.jmodel.po.GitWebhookPO;
import org.febit.libci.platform.test.db.RealPostgresTest;
import org.febit.libci.platform.test.db.SeedData;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

@RealPostgresTest
class GitWebhookDaoTest {

    private static final Long REPO = 9101L;

    private static GitWebhookPO seed(GitWebhookDao dao, String name, String deletedAt) {
        return SeedData.insertOne(dao, """
                {"projectId": 1, "repoId": "%s", "name": "%s"%s}
                """.formatted(REPO, name, deletedAt == null ? "" : ", \"deletedAt\": \"" + deletedAt + "\""));
    }

    @Test
    void findByIdReturnsTheLiveWebhook(GitWebhookDao dao) {
        var po = seed(dao, "push", null);

        assertEquals(po.getId(), dao.findById(po.getId()).getId());
    }

    @Test
    void findByIdSkipsSoftDeletedWebhooks(GitWebhookDao dao) {
        var deleted = seed(dao, "gone", "2026-01-01T00:00:00Z");

        assertNull(dao.findById(deleted.getId()));
    }

    @Test
    void findByIdMissesUnknownWebhook(GitWebhookDao dao) {
        assertNull(dao.findById(999L));
    }
}
