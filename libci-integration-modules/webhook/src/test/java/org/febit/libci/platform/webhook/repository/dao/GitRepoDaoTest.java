/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.webhook.repository.dao;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.auth.Auths;
import org.febit.libci.platform.common.domain.git.GitInstanceKind;
import org.febit.libci.platform.jmodel.po.GitRepoPO;
import org.febit.libci.platform.jmodel.table.TGitInstance;
import org.febit.libci.platform.test.db.RealPostgresTest;
import org.febit.libci.platform.test.db.SeedData;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

@RealPostgresTest
class GitRepoDaoTest {

    private static Long seedInstance(GitRepoDao dao, String slug, Instant deletedAt) {
        var record = dao.conf().dsl().newRecord(TGitInstance.GIT_INSTANCE);
        record.setSlug(slug);
        record.setName(slug);
        record.setKind(GitInstanceKind.GITEA_CE);
        if (deletedAt != null) {
            record.setDeletedAt(deletedAt);
            record.setDeletedBy(Auths.SYSTEM.identifier());
        }
        record.insert();
        return record.getId();
    }

    private static GitRepoPO seedRepo(GitRepoDao dao, Long instanceId, String path, Instant deletedAt) {
        var po = new GitRepoPO();
        po.setProjectId(1L);
        po.setInstanceId(instanceId);
        po.setPath(path);
        po.setName("n-" + path);
        po.setDeletedAt(deletedAt);
        po.setDeletedBy(deletedAt == null ? null : Auths.SYSTEM.identifier());
        SeedData.insert(dao, po);
        return po;
    }

    @Test
    void findByIdReturnsTheLiveRepo(GitRepoDao dao) {
        var po = seedRepo(dao, seedInstance(dao, "gh", null), "acme/a", null);

        assertEquals(po.getId(), dao.findById(po.getId()).getId());
        assertEquals("acme/a", dao.findById(po.getId()).getPath());
    }

    @Test
    void findByIdSkipsSoftDeletedRepos(GitRepoDao dao) {
        var deleted = seedRepo(dao, seedInstance(dao, "gh", null), "acme/gone", Instant.now());

        assertNull(dao.findById(deleted.getId()));
        assertNull(dao.findById(9999L));
    }

    @Test
    void findBindingByIdResolvesPathAndKindThroughTheInstanceJoin(GitRepoDao dao) {
        var po = seedRepo(dao, seedInstance(dao, "gitea", null), "acme/demo", null);

        var binding = dao.findBindingById(po.getId());

        assertEquals(po.getId(), binding.id());
        assertEquals("acme/demo", binding.path());
        assertEquals(GitInstanceKind.GITEA_CE, binding.kind());
    }

    @Test
    void findBindingByIdIsGoneWhenRepoOrInstanceIsSoftDeleted(GitRepoDao dao) {
        var onDeadInstance = seedRepo(dao, seedInstance(dao, "gh-old", Instant.now()), "acme/dead-instance", null);
        var deletedRepo = seedRepo(dao, seedInstance(dao, "gh", null), "acme/gone", Instant.now());

        assertNull(dao.findBindingById(onDeadInstance.getId()));
        assertNull(dao.findBindingById(deletedRepo.getId()));
        assertNull(dao.findBindingById(9999L));
    }
}
