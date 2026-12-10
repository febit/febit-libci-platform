/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.webhook.repository;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.auth.Auths;
import org.febit.libci.platform.common.domain.ci.CiOption;
import org.febit.libci.platform.common.domain.git.GitInstanceKind;
import org.febit.libci.platform.jmodel.po.GitRepoPO;
import org.febit.libci.platform.jmodel.table.TGitInstance;
import org.febit.libci.platform.test.db.RealPostgresTest;
import org.febit.libci.platform.test.db.SeedData;
import org.febit.libci.platform.webhook.repository.dao.CiSettingsDao;
import org.febit.libci.platform.webhook.repository.dao.GitRepoDao;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@RealPostgresTest
class GitRepoRepoTest {

    private static final Long REPO = 9101L;

    private static Long seedInstance(GitRepoDao dao) {
        var record = dao.conf().dsl().newRecord(TGitInstance.GIT_INSTANCE);
        record.setSlug("gitea");
        record.setName("gitea");
        record.setKind(GitInstanceKind.GITEA_CE);
        record.insert();
        return record.getId();
    }

    private static GitRepoPO seedRepo(GitRepoDao dao) {
        var po = new GitRepoPO();
        po.setProjectId(1L);
        po.setInstanceId(seedInstance(dao));
        po.setPath("acme/demo");
        po.setName("demo");
        SeedData.insert(dao, po);
        return po;
    }

    private static void seedRules(CiSettingsDao dao, Long repoId, String jsonRules) {
        SeedData.insertOne(dao, """
                {"gitRepoId": "%s", "projectId": 1, "key": "%s", "value": %s}
                """.formatted(repoId, CiOption.REPO_PROTECTED_REFS.name(), jsonRules));
    }

    @Test
    void isProtectedRefIsFalseWithoutAnyRule(GitRepoDao gitRepoDao, CiSettingsDao ciSettingsDao) {
        var repo = new GitRepoRepo(gitRepoDao, ciSettingsDao);

        assertFalse(repo.isProtectedRef(REPO, "refs/heads/main"));
    }

    @Test
    void isProtectedRefMatchesTheConfiguredRules(GitRepoDao gitRepoDao, CiSettingsDao ciSettingsDao) {
        var repo = new GitRepoRepo(gitRepoDao, ciSettingsDao);
        seedRules(ciSettingsDao, REPO, """
                [{"pattern": "refs/heads/main", "matchType": "EXACT"},
                 {"pattern": "refs/heads/release/", "matchType": "PREFIX"}]
                """);

        assertTrue(repo.isProtectedRef(REPO, "refs/heads/main"));
        assertTrue(repo.isProtectedRef(REPO, "refs/heads/release/1.x"));
        assertFalse(repo.isProtectedRef(REPO, "refs/heads/dev"));
        assertFalse(repo.isProtectedRef(9999L, "refs/heads/main"));
    }

    @Test
    void isProtectedRefIgnoresUnfilledRuleRows(GitRepoDao gitRepoDao, CiSettingsDao ciSettingsDao) {
        var repo = new GitRepoRepo(gitRepoDao, ciSettingsDao);
        seedRules(ciSettingsDao, REPO, """
                [{"pattern": "", "matchType": "EXACT"}, {"matchType": "PREFIX"}]
                """);

        assertFalse(repo.isProtectedRef(REPO, "refs/heads/main"));
    }

    @Test
    void findBindingByIdReadsPathAndKindTogether(GitRepoDao gitRepoDao, CiSettingsDao ciSettingsDao) {
        var repo = new GitRepoRepo(gitRepoDao, ciSettingsDao);
        var po = seedRepo(gitRepoDao);

        var binding = repo.findBindingById(po.getId());

        assertEquals("acme/demo", binding.path());
        assertEquals(GitInstanceKind.GITEA_CE, binding.kind());
    }

    @Test
    void findBindingByIdIsNullForUnknownRepo(GitRepoDao gitRepoDao, CiSettingsDao ciSettingsDao) {
        var repo = new GitRepoRepo(gitRepoDao, ciSettingsDao);

        assertNull(repo.findBindingById(9999L));
    }

    @Test
    void findBindingByIdIsNullForRepoOnASoftDeletedInstance(GitRepoDao dao, CiSettingsDao ciSettingsDao) {
        var instanceId = seedInstance(dao);
        dao.conf().dsl().update(TGitInstance.GIT_INSTANCE)
                .set(TGitInstance.GIT_INSTANCE.DELETED_AT, Instant.now())
                .set(TGitInstance.GIT_INSTANCE.DELETED_BY, Auths.SYSTEM.identifier())
                .where(TGitInstance.GIT_INSTANCE.ID.eq(instanceId))
                .execute();

        var po = new GitRepoPO();
        po.setProjectId(1L);
        po.setInstanceId(instanceId);
        po.setPath("acme/gone");
        po.setName("gone");
        SeedData.insert(dao, po);

        assertNull(new GitRepoRepo(dao, ciSettingsDao).findBindingById(po.getId()));
    }
}
