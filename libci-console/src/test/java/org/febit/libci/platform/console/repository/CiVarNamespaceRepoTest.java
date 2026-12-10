/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository;

import org.febit.lang.protocol.BusinessException;
import org.febit.lang.protocol.Pagination;
import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.common.domain.auth.AppAuthImpl;
import org.febit.libci.platform.common.domain.auth.SubjectKind;
import org.febit.libci.platform.console.model.ci.CiVarNamespaceFilter;
import org.febit.libci.platform.console.model.ci.CiVarNamespaceForm;
import org.febit.libci.platform.console.repository.dao.CiVarNamespaceDao;
import org.febit.libci.platform.console.support.ArchivedGuard;
import org.febit.libci.platform.jmodel.po.CiVarNamespacePO;
import org.febit.libci.platform.test.db.RealPostgresTest;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;

/**
 * Real database: duplicate/missing branches go through the real unique index, so a mock cannot fake them.
 */
@RealPostgresTest
class CiVarNamespaceRepoTest {

    private static final AppAuth OPERATOR = AppAuthImpl.builder()
            .sid(900L)
            .kind(SubjectKind.USER)
            .identifier("user:900")
            .displayName("Tester")
            .build();

    private final ArchivedGuard guard = mock(ArchivedGuard.class);

    private CiVarNamespaceRepo repo(CiVarNamespaceDao dao) {
        return new CiVarNamespaceRepo(OPERATOR, dao, guard);
    }

    private static CiVarNamespaceForm formOf(Long projectId, String name) {
        var form = new CiVarNamespaceForm();
        form.setProjectId(projectId);
        form.setName(name);
        return form;
    }

    @Test
    void createMaterializesSchemaDefaultsAndAudit(CiVarNamespaceDao dao) {
        var po = repo(dao).create(formOf(1L, "prod"));

        assertNotNull(po.getId());
        assertEquals("prod", po.getName());
        assertEquals("other", po.getTier());
        assertFalse(po.getProtected());
        assertFalse(po.getRequireApproval());
        assertEquals("", po.getDescription());
        assertEquals(OPERATOR.identifier(), po.getCreatedBy());

        assertEquals(po.getId(), dao.findByProjectAndName(1L, "prod").getId());
    }

    @Test
    void createAppliesEveryFormField(CiVarNamespaceDao dao) {
        var autoStopAt = Instant.parse("2026-05-01T00:00:00Z");
        var form = formOf(1L, "prod");
        form.setTier("production");
        form.setIsProtected(true);
        form.setRequireApproval(true);
        form.setDescription("main namespace");
        form.setAutoStopAt(autoStopAt);

        var po = repo(dao).create(form);

        assertEquals("production", po.getTier());
        assertTrue(po.getProtected());
        assertTrue(po.getRequireApproval());
        assertEquals("main namespace", po.getDescription());
        assertEquals(autoStopAt, po.getAutoStopAt());
    }

    @Test
    void createRejectsDuplicateNameWithinProject(CiVarNamespaceDao dao) {
        var repo = repo(dao);
        repo.create(formOf(1L, "prod"));

        assertThatThrownBy(() -> repo.create(formOf(1L, "prod")))
                .isInstanceOf(BusinessException.class);

        assertNotNull(repo.create(formOf(2L, "prod")));
    }

    @Test
    void createRejectsMissingProjectId(CiVarNamespaceDao dao) {
        var form = formOf(null, "prod");

        assertThatThrownBy(() -> repo(dao).create(form))
                .isInstanceOf(BusinessException.class);
        assertNull(dao.findByProjectAndName(1L, "prod"));
    }

    @Test
    void requireResolvesByIdAndByProjectName(CiVarNamespaceDao dao) {
        var repo = repo(dao);
        var created = repo.create(formOf(1L, "prod"));

        assertEquals(created.getId(), repo.require(created.getId()).getId());
        assertEquals(created.getId(), repo.require(1L, "prod").getId());

        assertThatThrownBy(() -> repo.require(999L)).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> repo.require(1L, "nope")).isInstanceOf(BusinessException.class);
    }

    @Test
    void updateRenamesAndDropsTheOldName(CiVarNamespaceDao dao) {
        var repo = repo(dao);
        var created = repo.create(formOf(1L, "prod"));

        repo.update(1L, "prod", formOf(1L, "prod"));
        assertEquals("prod", repo.require(1L, "prod").getName());

        repo.update(1L, "prod", formOf(1L, "production"));

        assertEquals("production", repo.require(1L, "production").getName());
        assertNull(dao.findByProjectAndName(1L, "prod"));
        assertNotNull(dao.findByProjectAndName(1L, "production"));
    }

    @Test
    void updateRejectsNameTakenByAnotherNamespaceOfSameProject(CiVarNamespaceDao dao) {
        var repo = repo(dao);
        var first = repo.create(formOf(1L, "prod"));
        repo.create(formOf(1L, "staging"));

        assertThatThrownBy(() -> repo.update(1L, "prod", formOf(1L, "staging")))
                .isInstanceOf(BusinessException.class);

        repo.update(1L, "prod", formOf(1L, "staging-2"));
        assertNotNull(repo.require(1L, "staging-2"));
    }

    @Test
    void updateToleratesNullFields(CiVarNamespaceDao dao) {
        var repo = repo(dao);
        var created = repo.create(formOf(1L, "prod"));

        var form = new CiVarNamespaceForm();
        form.setTier("production");

        repo.update(1L, "prod", form);
        var updated = repo.require(1L, "prod");

        assertEquals("prod", updated.getName());
        assertEquals("", updated.getDescription());
        assertEquals("production", updated.getTier());
        assertEquals(OPERATOR.identifier(), updated.getUpdatedBy());
    }

    @Test
    void listAndSearchApplyTheFilter(CiVarNamespaceDao dao) {
        var repo = repo(dao);
        repo.create(formOf(1L, "prod"));
        repo.create(formOf(1L, "dev"));
        repo.create(formOf(2L, "prod"));

        var filter = new CiVarNamespaceFilter();
        filter.setProjectId(1L);

        assertThat(repo.list(filter))
                .extracting(CiVarNamespacePO::getName)
                .containsExactlyInAnyOrder("prod", "dev");

        var page = repo.search(Pagination.of(1, 1), filter);
        assertThat(page.getRows()).hasSize(1);
    }

    @Test
    void listSkipsSoftDeletedRows(CiVarNamespaceDao dao) {
        var repo = repo(dao);
        var created = repo.create(formOf(1L, "prod"));
        repo.create(formOf(1L, "dev"));

        repo.delete(1L, "prod");

        var filter = new CiVarNamespaceFilter();
        filter.setProjectId(1L);
        assertThat(repo.list(filter)).extracting(CiVarNamespacePO::getName).containsExactly("dev");
    }

    @Test
    void deleteSoftDeletesAndRequiresAnAliveRow(CiVarNamespaceDao dao) {
        var repo = repo(dao);
        var created = repo.create(formOf(1L, "prod"));

        repo.delete(1L, "prod");

        assertNull(dao.findByProjectAndName(1L, "prod"));
        var deleted = dao.findById(created.getId());
        assertEquals(OPERATOR.identifier(), deleted.getDeletedBy());

        assertThatThrownBy(() -> repo.delete(1L, "prod")).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> repo.delete(999L, "prod")).isInstanceOf(BusinessException.class);
    }
}
