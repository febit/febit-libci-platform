/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.lite;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;

import org.febit.libci.platform.common.domain.access.Visibility;
import org.febit.libci.platform.console.model.aware.ProjectMembershipAware;
import org.febit.libci.platform.console.model.project.ProjectMembershipVO;
import org.febit.libci.platform.jmodel.po.ProjectPO;

import org.jspecify.annotations.Nullable;

@lombok.Getter
@lombok.Setter
@JsonPropertyOrder({
        "id",
        "name",
})
public class ProjectLiteVO implements ProjectMembershipAware {

    private Long id;
    private String name;
    private String path;
    private String fullPath;
    private Long spaceId;
    private Visibility visibility;
    private Boolean archived;
    private String description;
    private int avatarRevision;
    @Nullable
    private ProjectMembershipVO membership;

    public static ProjectLiteVO of(ProjectPO po) {
        var vo = new ProjectLiteVO();
        vo.setId(po.getId());
        vo.setName(po.getName());
        vo.setPath(po.getPath());
        vo.setFullPath(po.getFullPath());
        vo.setSpaceId(po.getSpaceId());
        vo.setVisibility(po.getVisibility());
        vo.setArchived(po.getArchived());
        vo.setDescription(po.getDescription());
        vo.setAvatarRevision(po.getAvatarRevision());
        return vo;
    }

    public static ProjectLiteVO of(ProjectPO po, ProjectMembershipVO membership) {
        var vo = of(po);
        vo.setMembership(membership);
        return vo;
    }

    @JsonIgnore
    @Override
    public Long getProjectId() {
        return id;
    }
}
