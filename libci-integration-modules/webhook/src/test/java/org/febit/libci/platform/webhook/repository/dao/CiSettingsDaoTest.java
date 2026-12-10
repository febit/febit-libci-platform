/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.webhook.repository.dao;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.domain.ci.CiOption;
import org.febit.libci.platform.test.db.RealPostgresTest;
import org.febit.libci.platform.test.db.SeedData;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * {@code value} is JSONB holding the JSON value itself, so string literals keep their quotes.
 */
@RealPostgresTest
class CiSettingsDaoTest {

    private static final Long REPO_A = 9101L;
    private static final Long REPO_B = 9102L;

    private static void seed(CiSettingsDao dao, Long repoId, CiOption key, String jsonValue) {
        SeedData.insertOne(dao, """
                {"gitRepoId": "%s", "projectId": 1, "key": "%s", "value": %s}
                """.formatted(repoId, key.name(), jsonValue));
    }

    @Test
    void findValueByRepoKeyReturnsTheJsonbValueForThatRepoAndKey(CiSettingsDao dao) {
        seed(dao, REPO_A, CiOption.REPO_DEFAULT_BRANCH, "\"develop\"");
        seed(dao, REPO_A, CiOption.WORKFLOW_AUTO_CANCEL, "true");
        seed(dao, REPO_B, CiOption.REPO_DEFAULT_BRANCH, "\"main\"");

        assertEquals("develop", dao.findValueByRepoKey(REPO_A, CiOption.REPO_DEFAULT_BRANCH));
        assertEquals(Boolean.TRUE, dao.findValueByRepoKey(REPO_A, CiOption.WORKFLOW_AUTO_CANCEL));
        assertEquals("main", dao.findValueByRepoKey(REPO_B, CiOption.REPO_DEFAULT_BRANCH));
    }

    @Test
    void findValueByRepoKeyMissesUnknownKeyOrRepo(CiSettingsDao dao) {
        seed(dao, REPO_A, CiOption.REPO_DEFAULT_BRANCH, "\"develop\"");

        assertNull(dao.findValueByRepoKey(REPO_A, CiOption.WORKFLOW_AUTO_CANCEL));
        assertNull(dao.findValueByRepoKey(9999L, CiOption.REPO_DEFAULT_BRANCH));
    }

    @Test
    void jsonRoundTripKeepsTheShapeOfStructuredValues(CiSettingsDao dao) {
        SeedData.insertOne(dao, """
                {"gitRepoId": "%s", "projectId": 1, "key": "%s", "value": {"branch": "main", "depth": 2}}
                """.formatted(REPO_A, CiOption.REPO_DEFAULT_BRANCH.name()));

        var value = (Map<?, ?>) dao.findValueByRepoKey(REPO_A, CiOption.REPO_DEFAULT_BRANCH);

        assertEquals("main", value.get("branch"));
        assertEquals(2, value.get("depth"));
    }
}
