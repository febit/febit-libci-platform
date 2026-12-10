/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository.dao;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.auth.Auths;
import org.febit.libci.platform.jmodel.po.CiVariablePO;
import org.febit.libci.platform.test.db.RealPostgresTest;
import org.febit.libci.platform.test.db.SeedData;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Each scope has its own unique key (partial indexes excluding soft-deleted rows); finders only ever see
 * {@code deleted_at IS NULL}.
 */
@RealPostgresTest
class CiVariableDaoTest {

    private static final Long REPO = 9101L;

    private static CiVariablePO seed(CiVariableDao dao, String json) {
        return SeedData.insertOne(dao, json);
    }

    @Test
    void findBySystemMatchesKeyAndNamespaceOnly(CiVariableDao dao) {
        var po = seed(dao, """
                {"scope": "SYSTEM", "key": "TOKEN", "namespace": "prod"}
                """);

        assertEquals(po.getId(), dao.findBySystem("TOKEN", "prod").getId());
        assertNull(dao.findBySystem("TOKEN", "dev"));
        assertNull(dao.findBySystem("OTHER", "prod"));
    }

    @Test
    void findByProjectScopesToThatProject(CiVariableDao dao) {
        seed(dao, """
                {"scope": "PROJECT", "projectId": 1, "key": "TOKEN", "namespace": "prod"}
                """);
        seed(dao, """
                {"scope": "PROJECT", "projectId": 2, "key": "TOKEN", "namespace": "prod"}
                """);

        assertEquals(1L, dao.findByProject(1L, "TOKEN", "prod").getProjectId());
        assertEquals(2L, dao.findByProject(2L, "TOKEN", "prod").getProjectId());
        assertNull(dao.findByProject(3L, "TOKEN", "prod"));
    }

    @Test
    void findByRepoScopesToThatRepo(CiVariableDao dao) {
        seed(dao, """
                {"scope": "GIT_REPO", "gitRepoId": %s, "key": "TOKEN", "namespace": "prod"}
                """.formatted(REPO));

        assertNotNull(dao.findByRepo(REPO, "TOKEN", "prod"));
        assertNull(dao.findByRepo(9999L, "TOKEN", "prod"));
    }

    @Test
    void softDeletedRowsAreInvisibleToEveryFinder(CiVariableDao dao) {
        var system = seed(dao, """
                {"scope": "SYSTEM", "key": "TOKEN", "namespace": "prod"}
                """);
        var project = seed(dao, """
                {"scope": "PROJECT", "projectId": 1, "key": "TOKEN", "namespace": "prod"}
                """);
        var repo = seed(dao, """
                {"scope": "GIT_REPO", "gitRepoId": %s, "key": "TOKEN", "namespace": "prod"}
                """.formatted(REPO));

        assertEquals(1, dao.deleteById(system.getId(), Auths.ADMIN));
        assertEquals(1, dao.deleteById(project.getId(), Auths.ADMIN));
        assertEquals(1, dao.deleteById(repo.getId(), Auths.ADMIN));

        assertNull(dao.findBySystem("TOKEN", "prod"));
        assertNull(dao.findByProject(1L, "TOKEN", "prod"));
        assertNull(dao.findByRepo(REPO, "TOKEN", "prod"));

        var deleted = dao.findById(system.getId());
        assertNotNull(deleted.getDeletedAt());
        assertEquals(Auths.ADMIN.identifier(), deleted.getDeletedBy());
    }

    @Test
    void deleteByIdIsIdempotent(CiVariableDao dao) {
        var po = seed(dao, """
                {"scope": "SYSTEM", "key": "TOKEN", "namespace": "prod"}
                """);

        assertEquals(1, dao.deleteById(po.getId(), Auths.ADMIN));
        assertThat(dao.deleteById(po.getId(), Auths.ADMIN)).isZero();
    }

    @Test
    void softDeleteFreesTheUniqueKey(CiVariableDao dao) {
        var po = seed(dao, """
                {"scope": "SYSTEM", "key": "TOKEN", "namespace": "prod"}
                """);
        dao.deleteById(po.getId(), Auths.ADMIN);

        var rebuilt = seed(dao, """
                {"scope": "SYSTEM", "key": "TOKEN", "namespace": "prod"}
                """);

        assertEquals(rebuilt.getId(), dao.findBySystem("TOKEN", "prod").getId());
    }
}
