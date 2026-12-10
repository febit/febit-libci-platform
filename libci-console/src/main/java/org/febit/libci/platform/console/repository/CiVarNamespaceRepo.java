/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository;

import org.febit.boot.util.Errors;
import org.febit.lang.protocol.Page;
import org.febit.lang.protocol.Pagination;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.console.model.ci.CiVarNamespaceFilter;
import org.febit.libci.platform.console.model.ci.CiVarNamespaceForm;
import org.febit.libci.platform.console.repository.dao.CiVarNamespaceDao;
import org.febit.libci.platform.console.support.ArchivedGuard;
import org.febit.libci.platform.console.util.ConsoleErrors;
import org.febit.libci.platform.jmodel.po.CiVarNamespacePO;

import org.jspecify.annotations.Nullable;

import java.util.List;

import static org.febit.lang.util.Defaults.nvl;

@Repository
@lombok.RequiredArgsConstructor
public class CiVarNamespaceRepo {

    private static final String DEFAULT_TIER = "other";

    private final AppAuth auth;
    private final CiVarNamespaceDao dao;
    private final ArchivedGuard guard;

    public CiVarNamespacePO require(Long id) {
        var po = dao.findById(id);
        Errors.NOT_FOUND.whenNull(po, "Ci-var-namespace not found: {0}", id);
        assert po != null;
        return po;
    }

    public CiVarNamespacePO require(Long projectId, String name) {
        var po = dao.findByProjectAndName(projectId, name);
        Errors.NOT_FOUND.whenNull(po, "Ci-var-namespace not found: {0} in project {1}", name, projectId);
        assert po != null;
        return po;
    }

    public List<CiVarNamespacePO> list(CiVarNamespaceFilter form) {
        return dao.listBy(form);
    }

    public Page<CiVarNamespacePO> search(Pagination page, CiVarNamespaceFilter form) {
        return dao.page(page, form);
    }

    @Transactional(rollbackFor = Exception.class)
    public CiVarNamespacePO create(CiVarNamespaceForm form) {
        Errors.ILLEGAL_ARG.whenNull(form.getProjectId(), "projectId required");
        guard.requireProjectActive(form.getProjectId());
        assertSlugAbsent(form.getProjectId(), form.getName(), null);
        var po = new CiVarNamespacePO();
        po.setProjectId(form.getProjectId());
        po.setName(form.getName());
        apply(po, form);
        po.setTier(nvl(po.getTier(), DEFAULT_TIER));
        po.setProtected(Boolean.TRUE.equals(po.getProtected()));
        po.setRequireApproval(Boolean.TRUE.equals(po.getRequireApproval()));
        po.setDescription(nvl(po.getDescription(), ""));
        po.created(auth);
        dao.insert(po);
        return po;
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(Long projectId, String name, CiVarNamespaceForm form) {
        guard.requireProjectActive(projectId);
        var po = require(projectId, name);
        if (form.getName() != null && !form.getName().equals(po.getName())) {
            assertSlugAbsent(projectId, form.getName(), po.getId());
        }
        dao.updateBase(po.getId(), form.getName(), form.getDescription(), auth);
        dao.updatePolicy(
                po.getId(),
                form.getTier(),
                form.getIsProtected(),
                form.getRequireApproval(),
                form.getAutoStopAt(),
                auth
        );
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(Long projectId, String name) {
        guard.requireProjectActive(projectId);
        dao.deleteById(require(projectId, name).getId(), auth);
    }

    private void assertSlugAbsent(Long projectId, String name, @Nullable Long exceptId) {
        ConsoleErrors.CONSOLE_NAME_CONFLICT.whenFalse(
                !dao.existsByProjectAndName(projectId, name, exceptId),
                "ci-var-namespace name conflict: {0}", name
        );
    }

    private void apply(CiVarNamespacePO po, CiVarNamespaceForm form) {
        if (form.getName() != null) {
            po.setName(form.getName());
        }
        if (form.getTier() != null) {
            po.setTier(form.getTier());
        }
        if (form.getIsProtected() != null) {
            po.setProtected(form.getIsProtected());
        }
        if (form.getRequireApproval() != null) {
            po.setRequireApproval(form.getRequireApproval());
        }
        if (form.getAutoStopAt() != null) {
            po.setAutoStopAt(form.getAutoStopAt());
        }
        if (form.getDescription() != null) {
            po.setDescription(form.getDescription());
        }
    }
}
