/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.project;

import com.fasterxml.jackson.annotation.JsonPropertyOrder;

import org.febit.libci.platform.common.domain.access.ProjectRole;
import org.febit.libci.platform.jmodel.po.ProjectMemberPO;

import java.time.Instant;
import java.util.List;

@lombok.Getter
@lombok.Setter
@JsonPropertyOrder({
        "id",
})
public class ProjectMemberVO {

    private Long id;
    private Long projectId;
    private Long accountId;
    private List<ProjectRole> roles;
    private Instant createdAt;
    private Instant updatedAt;

    public static ProjectMemberVO of(ProjectMemberPO po) {
        var vo = new ProjectMemberVO();
        vo.setId(po.getId());
        vo.setProjectId(po.getProjectId());
        vo.setAccountId(po.getAccountId());
        vo.setRoles(po.getRoles());
        vo.setCreatedAt(po.getCreatedAt());
        vo.setUpdatedAt(po.getUpdatedAt());
        return vo;
    }
}
