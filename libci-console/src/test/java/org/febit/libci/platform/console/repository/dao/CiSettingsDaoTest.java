/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository.dao;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.auth.Auths;
import org.febit.libci.platform.common.domain.ci.CiOption;
import org.febit.libci.platform.jmodel.po.CiSettingsPO;
import org.febit.libci.platform.test.db.RealPostgresTest;
import org.febit.libci.platform.test.db.SeedData;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

@RealPostgresTest
class CiSettingsDaoTest {

    private static final Long REPO_A = 9101L;
    private static final Long REPO_B = 9102L;

    private static CiSettingsPO settingOf(String value) {
        var po = new CiSettingsPO();
        po.setProjectId(1L);
        po.setGitRepoId(REPO_A);
        po.setKey(CiOption.REPO_DEFAULT_BRANCH);
        po.setValue(value);
        return po;
    }

    /**
     * {@code jsonValue} is the JSON value itself (strings must keep their quotes).
     */
    private static CiSettingsPO seed(
            CiSettingsDao dao, Long repoId, CiOption key, String jsonValue) {
        return SeedData.insertOne(dao, """
                {"gitRepoId": %s, "projectId": 1, "key": "%s", "value": %s}
                """.formatted(repoId, key.name(), jsonValue));
    }

    @Test
    void findByRepoKeyRoundTripsTheJsonbValue(CiSettingsDao dao) {
        var po = seed(dao, REPO_A, CiOption.REPO_DEFAULT_BRANCH, "\"main\"");
        seed(dao, REPO_A, CiOption.WORKFLOW_AUTO_CANCEL, "true");

        var found = dao.findByRepoKey(REPO_A, CiOption.REPO_DEFAULT_BRANCH);
        assertEquals(po.getId(), found.getId());
        assertEquals("main", found.getValue());
        assertEquals("main", dao.findValueByRepoKey(REPO_A, CiOption.REPO_DEFAULT_BRANCH));
        assertEquals(Boolean.TRUE, dao.findValueByRepoKey(REPO_A, CiOption.WORKFLOW_AUTO_CANCEL));

        assertNull(dao.findByRepoKey(REPO_A, CiOption.REPO_GIT_DEPTH));
        assertNull(dao.findValueByRepoKey(REPO_B, CiOption.REPO_DEFAULT_BRANCH));
    }

    @Test
    void upsertInsertsThenUpdatesTheSameRow(CiSettingsDao dao) {
        var po = settingOf("main");

        dao.upsert(po, Auths.ADMIN);

        var created = dao.findByRepoKey(REPO_A, CiOption.REPO_DEFAULT_BRANCH);
        assertEquals("main", created.getValue());
        assertEquals(Auths.ADMIN.identifier(), created.getCreatedBy());
        assertEquals(Auths.ADMIN.identifier(), created.getUpdatedBy());

        po.setValue("develop");
        dao.upsert(po, Auths.SYSTEM);

        var updated = dao.findByRepoKey(REPO_A, CiOption.REPO_DEFAULT_BRANCH);
        assertEquals(created.getId(), updated.getId());
        assertEquals("develop", updated.getValue());
        assertEquals(Auths.ADMIN.identifier(), updated.getCreatedBy());
        assertEquals(Auths.SYSTEM.identifier(), updated.getUpdatedBy());
    }

    @Test
    void upsertKeepsAuditFieldsCarriedByThePo(CiSettingsDao dao) {
        var po = settingOf("main");
        po.setCreatedBy("carried");
        po.setUpdatedBy("carried");

        dao.upsert(po, Auths.ADMIN);

        var created = dao.findByRepoKey(REPO_A, CiOption.REPO_DEFAULT_BRANCH);
        assertEquals("carried", created.getCreatedBy());
        assertEquals("carried", created.getUpdatedBy());
    }

    @Test
    void upsertKeepsExplicitAuditTimestamps(CiSettingsDao dao) {
        var createdAt = Instant.parse("2026-03-01T00:00:00Z");
        var updatedAt = Instant.parse("2026-03-02T00:00:00Z");
        var po = settingOf("main");
        po.setCreatedAt(createdAt);
        po.setUpdatedAt(updatedAt);

        dao.upsert(po, Auths.ADMIN);

        var created = dao.findByRepoKey(REPO_A, CiOption.REPO_DEFAULT_BRANCH);
        assertEquals(createdAt, created.getCreatedAt());
        assertEquals(updatedAt, created.getUpdatedAt());
    }

    @Test
    void deleteByRepoKeyRemovesOnlyThatKeyOfThatRepo(CiSettingsDao dao) {
        seed(dao, REPO_A, CiOption.REPO_DEFAULT_BRANCH, "\"main\"");
        seed(dao, REPO_A, CiOption.WORKFLOW_AUTO_CANCEL, "true");
        seed(dao, REPO_B, CiOption.REPO_DEFAULT_BRANCH, "\"other\"");

        assertEquals(1, dao.deleteByRepoKey(REPO_A, CiOption.REPO_DEFAULT_BRANCH));

        assertNull(dao.findByRepoKey(REPO_A, CiOption.REPO_DEFAULT_BRANCH));
        assertNotNull(dao.findByRepoKey(REPO_A, CiOption.WORKFLOW_AUTO_CANCEL));
        assertNotNull(dao.findByRepoKey(REPO_B, CiOption.REPO_DEFAULT_BRANCH));
    }
}
