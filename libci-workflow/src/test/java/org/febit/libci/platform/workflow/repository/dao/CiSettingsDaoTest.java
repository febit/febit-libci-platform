/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.repository.dao;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.domain.ci.CiOption;
import org.febit.libci.platform.jmodel.po.CiSettingsPO;
import org.febit.libci.platform.test.db.RealPostgresTest;
import org.febit.libci.platform.test.db.SeedData;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

/**
 * {@code value} is JSONB holding the JSON value itself, so string literals keep their quotes.
 */
@RealPostgresTest
class CiSettingsDaoTest {

    private static final Long REPO_A = 9101L;
    private static final Long REPO_B = 9102L;

    private static CiSettingsPO seed(CiSettingsDao dao, Long repoId, CiOption key, String jsonValue) {
        return SeedData.insertOne(dao, """
                {"gitRepoId": %s, "projectId": 1, "key": "%s", "value": %s}
                """.formatted(repoId, key.name(), jsonValue));
    }

    private static Object valueOf(List<CiSettingsPO> rows, CiOption key) {
        return rows.stream()
                .filter(row -> row.getKey() == key)
                .findFirst()
                .orElseThrow()
                .getValue();
    }

    @Test
    void listByRepoIdReturnsThatRepoOnlyAndRoundTripsJsonValues(CiSettingsDao dao) {
        seed(dao, REPO_A, CiOption.REPO_DEFAULT_BRANCH, "\"develop\"");
        seed(dao, REPO_A, CiOption.WORKFLOW_AUTO_CANCEL, "true");
        seed(dao, REPO_B, CiOption.REPO_DEFAULT_BRANCH, "\"main\"");

        var rows = dao.listByRepoId(REPO_A);

        assertEquals(2, rows.size());
        assertEquals("develop", valueOf(rows, CiOption.REPO_DEFAULT_BRANCH));
        assertEquals(Boolean.TRUE, valueOf(rows, CiOption.WORKFLOW_AUTO_CANCEL));
    }

    @Test
    void listByRepoIdOnUnknownRepoReturnsEmpty(CiSettingsDao dao) {
        seed(dao, REPO_A, CiOption.REPO_DEFAULT_BRANCH, "\"develop\"");

        assertThat(dao.listByRepoId(9999L)).isEmpty();
    }
}
