/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.repository.dao;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.jmodel.po.CiVariablePO;
import org.febit.libci.platform.test.db.RealPostgresTest;
import org.febit.libci.platform.test.db.SeedData;

import static org.assertj.core.api.Assertions.assertThat;

@RealPostgresTest
class CiVariableDaoTest {

    private static final Long REPO_ID = 9101L;
    private static final Long OTHER_REPO_ID = 9102L;

    private static CiVariablePO seed(CiVariableDao dao, String json) {
        return SeedData.insertOne(dao, json);
    }

    @Test
    void listForJobUnionsSystemProjectAndRepoScopes(CiVariableDao dao) {
        seed(dao, """
                {"scope": "SYSTEM", "kind": "ENV", "key": "SYS", "namespace": "prod"}
                """);
        seed(dao, """
                {"scope": "PROJECT", "projectId": 1, "kind": "ENV", "key": "PROJ", "namespace": "prod"}
                """);
        seed(dao, """
                {"scope": "GIT_REPO", "gitRepoId": %s, "kind": "FILE", "key": "REPO", "namespace": "prod"}
                """.formatted(REPO_ID));
        seed(dao, """
                {"scope": "PROJECT", "projectId": 2, "kind": "ENV", "key": "OTHER_PROJ", "namespace": "prod"}
                """);
        seed(dao, """
                {"scope": "GIT_REPO", "gitRepoId": %s, "kind": "ENV", "key": "OTHER_REPO", "namespace": "prod"}
                """.formatted(OTHER_REPO_ID));
        seed(dao, """
                {"scope": "SYSTEM", "kind": "ENV", "key": "OTHER_NS", "namespace": "dev"}
                """);

        assertThat(dao.listForJob("prod", 1L, REPO_ID))
                .extracting(CiVariablePO::getKey)
                .containsExactlyInAnyOrder("SYS", "PROJ", "REPO");
    }

    @Test
    void listForJobDropsSoftDeletedVariables(CiVariableDao dao) {
        seed(dao, """
                {"scope": "SYSTEM", "kind": "ENV", "key": "ALIVE", "namespace": "prod"}
                """);
        seed(dao, """
                {"scope": "SYSTEM", "kind": "ENV", "key": "GONE", "namespace": "prod",
                 "deletedAt": "2026-01-01T00:00:00Z", "deletedBy": "admin"}
                """);

        assertThat(dao.listForJob("prod", 1L, REPO_ID))
                .extracting(CiVariablePO::getKey)
                .containsExactly("ALIVE");
    }

    @Test
    void listForJobKeepsSystemScopeGlobalButHonoursNamespace(CiVariableDao dao) {
        seed(dao, """
                {"scope": "SYSTEM", "kind": "ENV", "key": "SYS", "namespace": "prod"}
                """);

        assertThat(dao.listForJob("prod", 99L, 9999L))
                .extracting(CiVariablePO::getKey)
                .containsExactly("SYS");
        assertThat(dao.listForJob("staging", 1L, REPO_ID)).isEmpty();
    }
}
