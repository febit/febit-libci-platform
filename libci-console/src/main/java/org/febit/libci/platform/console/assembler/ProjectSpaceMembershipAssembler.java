/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.assembler;

import org.febit.lang.util.Maps;
import org.springframework.stereotype.Service;

import org.febit.libci.platform.common.domain.access.ProjectSpaceRole;
import org.febit.libci.platform.console.auth.ProjectSpaceAuthing;
import org.febit.libci.platform.console.model.aware.SpaceMembershipAware;
import org.febit.libci.platform.console.model.projectspace.ProjectSpaceMembershipVO;
import org.febit.libci.platform.console.repository.dao.ProjectSpaceMemberDao;
import org.febit.libci.platform.jmodel.po.ProjectSpaceMemberPO;

import org.jspecify.annotations.Nullable;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@lombok.RequiredArgsConstructor
public class ProjectSpaceMembershipAssembler {

    private final ProjectSpaceAuthing authing;
    private final ProjectSpaceMemberDao dao;

    public ProjectSpaceMembershipVO vo(Long spaceId, boolean admin, @Nullable ProjectSpaceRole role) {
        return ProjectSpaceMembershipVO.of(spaceId, admin, role);
    }

    public void fill(@Nullable SpaceMembershipAware aware) {
        if (aware == null) {
            return;
        }
        fillAll(List.of(aware));
    }

    public void fillAll(@Nullable Collection<? extends SpaceMembershipAware> collection) {
        if (collection == null || collection.isEmpty()) {
            return;
        }
        long accountId = authing.accountId();
        boolean admin = authing.isAdmin();
        var spaceIds = new LinkedHashSet<Long>();
        for (var aware : collection) {
            var id = aware.getSpaceId();
            if (id != null) {
                spaceIds.add(id);
            }
        }
        var roleBySpace = resolveRoles(spaceIds, accountId);
        for (var aware : collection) {
            var id = aware.getSpaceId();
            if (id == null) {
                continue;
            }
            var role = roleBySpace.get(id);
            aware.setMembership(ProjectSpaceMembershipVO.of(id, admin, role));
        }
    }

    private Map<Long, ProjectSpaceRole> resolveRoles(Set<Long> spaceIds, long accountId) {
        return Maps.mapping(
                dao.listBySpacesAndAccount(spaceIds, accountId),
                ProjectSpaceMemberPO::getSpaceId,
                po -> ProjectSpaceRole.of(po.getRole())
        );
    }
}
