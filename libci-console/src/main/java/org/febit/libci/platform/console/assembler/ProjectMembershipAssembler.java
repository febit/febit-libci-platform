/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.assembler;

import org.febit.lang.util.Lists;
import org.springframework.stereotype.Service;

import org.febit.libci.platform.common.domain.access.ProjectRole;
import org.febit.libci.platform.console.auth.ProjectAuthing;
import org.febit.libci.platform.console.model.aware.ProjectMembershipAware;
import org.febit.libci.platform.console.model.project.ProjectMembershipVO;
import org.febit.libci.platform.console.repository.dao.ProjectMemberDao;

import org.jspecify.annotations.Nullable;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@lombok.RequiredArgsConstructor
public class ProjectMembershipAssembler {

    private final ProjectAuthing authing;
    private final ProjectMemberDao dao;

    public ProjectMembershipVO vo(Long projectId, boolean admin, Set<ProjectRole> roles) {
        return ProjectMembershipVO.of(projectId, admin, roles);
    }

    public void fill(@Nullable ProjectMembershipAware aware) {
        if (aware == null) {
            return;
        }
        fillAll(List.of(aware));
    }

    public void fillAll(@Nullable Collection<? extends ProjectMembershipAware> collection) {
        if (collection == null || collection.isEmpty()) {
            return;
        }
        long accountId = authing.accountId();
        boolean admin = authing.isAdmin();
        var projectIds = new LinkedHashSet<Long>();
        for (var aware : collection) {
            var id = aware.getProjectId();
            if (id != null) {
                projectIds.add(id);
            }
        }
        var rolesByProject = resolveRoles(projectIds, accountId);
        for (var aware : collection) {
            var id = aware.getProjectId();
            if (id == null) {
                continue;
            }
            var roles = rolesByProject.getOrDefault(id, Set.of());
            aware.setMembership(ProjectMembershipVO.of(id, admin, roles));
        }
    }

    public List<ProjectMembershipVO> listByProjects(Collection<Long> projectIds) {
        long accountId = authing.accountId();
        boolean admin = authing.isAdmin();
        var rolesByProject = resolveRoles(new LinkedHashSet<>(projectIds), accountId);
        return Lists.collect(projectIds, id -> {
            var roles = rolesByProject.getOrDefault(id, Set.of());
            return ProjectMembershipVO.of(id, admin, roles);
        });
    }

    private Map<Long, Set<ProjectRole>> resolveRoles(Set<Long> projectIds, long accountId) {
        var map = new LinkedHashMap<Long, Set<ProjectRole>>();
        if (projectIds.isEmpty()) {
            return map;
        }
        for (var po : dao.listByProjectsAndAccount(projectIds, accountId)) {
            var roles = map.computeIfAbsent(po.getProjectId(), _ -> new LinkedHashSet<>());
            roles.addAll(po.getRoles());
        }
        return map;
    }
}
