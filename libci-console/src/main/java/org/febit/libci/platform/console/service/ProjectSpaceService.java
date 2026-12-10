/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.febit.libci.platform.common.domain.access.ProjectSpaceRole;
import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.console.model.projectspace.ProjectSpaceCreateForm;
import org.febit.libci.platform.console.model.projectspace.ProjectSpaceMemberPatchForm;
import org.febit.libci.platform.console.model.projectspace.ProjectSpaceMoveForm;
import org.febit.libci.platform.console.repository.ProjectRepo;
import org.febit.libci.platform.console.repository.ProjectSpaceMemberRepo;
import org.febit.libci.platform.console.repository.ProjectSpaceRepo;
import org.febit.libci.platform.jmodel.po.ProjectSpacePO;

import java.util.LinkedHashSet;
import java.util.List;

import static org.febit.lang.util.Defaults.nvl;

@Service
@lombok.RequiredArgsConstructor
public class ProjectSpaceService {

    private final AppAuth auth;
    private final ProjectSpaceRepo repo;
    private final ProjectSpaceMemberRepo memberRepo;
    private final ProjectRepo projectRepo;

    @Transactional(rollbackFor = Exception.class)
    public ProjectSpacePO create(ProjectSpaceCreateForm form) {
        var po = repo.create(form);
        addOwners(po.getId(), form);
        return po;
    }

    @Transactional(rollbackFor = Exception.class)
    public void patchPath(long id, String path) {
        repo.patchPath(id, path);
        recomputeSubtree(id);
    }

    @Transactional(rollbackFor = Exception.class)
    public void move(Long id, ProjectSpaceMoveForm form) {
        repo.move(id, form);
        var affected = recomputeSubtree(id);
        projectRepo.syncRootSpaceIds(affected);
    }

    private List<ProjectSpacePO> recomputeSubtree(long id) {
        var affected = repo.listSubtree(id);
        projectRepo.recomputeFullPaths(affected);
        return affected;
    }

    private void addOwners(long spaceId, ProjectSpaceCreateForm form) {
        var ownerIds = new LinkedHashSet<Long>();
        if (nvl(form.getOwnerSelf(), Boolean.TRUE)) {
            ownerIds.add(auth.sid());
        }
        if (form.getOwners() != null) {
            ownerIds.addAll(form.getOwners());
        }
        if (ownerIds.isEmpty()) {
            return;
        }
        var memberForm = new ProjectSpaceMemberPatchForm();
        memberForm.setAccountIds(ownerIds);
        memberForm.setRole(ProjectSpaceRole.OWNER);
        memberForm.setExactly(true);
        memberRepo.add(spaceId, memberForm);
    }
}
