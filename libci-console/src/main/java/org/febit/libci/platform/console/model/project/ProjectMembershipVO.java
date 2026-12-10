/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.project;

import org.febit.libci.platform.common.domain.access.*;
import org.febit.libci.platform.console.model.auth.AccessVO;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Schema(description = "Roles sorted ascending by capability; a super-admin bypass sets admin with empty roles")
@lombok.Getter
@lombok.Setter
public class ProjectMembershipVO {

    private static final List<Access> ALL_ACCESSES;

    static {
        var list = new ArrayList<Access>();
        Collections.addAll(list, ProjectAccess.values());
        Collections.addAll(list, GitRepoAccess.values());
        Collections.addAll(list, PipelinePlanAccess.values());
        Collections.addAll(list, JobAccess.values());
        Collections.addAll(list, PipelineAccess.values());
        Collections.addAll(list, RunnerAccess.values());
        ALL_ACCESSES = List.copyOf(list);
    }

    private Long projectId;
    private boolean admin;
    private List<ProjectRole> roles;
    private List<AccessVO> accesses;

    public static ProjectMembershipVO of(long projectId, boolean admin, Set<ProjectRole> roles) {
        var vo = new ProjectMembershipVO();
        vo.setProjectId(projectId);
        vo.setAdmin(admin);
        var sorted = roles.stream()
                .sorted()
                .toList();
        vo.setRoles(sorted);
        List<? extends Access> granted;
        if (admin) {
            granted = ALL_ACCESSES;
        } else {
            var merged = new LinkedHashSet<Access>();
            roles.forEach(role -> merged.addAll(role.getAccesses()));
            granted = List.copyOf(merged);
        }
        vo.setAccesses(granted.stream().map(AccessVO::of).toList());
        return vo;
    }
}
