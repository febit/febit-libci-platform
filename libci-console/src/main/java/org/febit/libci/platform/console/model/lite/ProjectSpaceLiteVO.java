/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.lite;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;

import org.febit.libci.platform.common.domain.access.Visibility;
import org.febit.libci.platform.console.model.aware.SpaceMembershipAware;
import org.febit.libci.platform.console.model.projectspace.ProjectSpaceMembershipVO;
import org.febit.libci.platform.jmodel.po.ProjectSpacePO;

import org.jspecify.annotations.Nullable;

@lombok.Getter
@lombok.Setter
@JsonPropertyOrder({
        "id",
        "name",
})
public class ProjectSpaceLiteVO implements SpaceMembershipAware {

    private Long id;
    private String name;
    private String path;
    private String fullPath;
    @Nullable
    private Long parentId;
    private Visibility visibility;
    private int avatarRevision;
    @Nullable
    private ProjectSpaceMembershipVO membership;

    public static ProjectSpaceLiteVO of(ProjectSpacePO po) {
        var vo = new ProjectSpaceLiteVO();
        vo.setId(po.getId());
        vo.setName(po.getName());
        vo.setPath(po.getPath());
        vo.setFullPath(po.getFullPath());
        vo.setParentId(po.getParentId());
        vo.setVisibility(po.getVisibility());
        vo.setAvatarRevision(po.getAvatarRevision());
        return vo;
    }

    public static ProjectSpaceLiteVO of(ProjectSpacePO po, ProjectSpaceMembershipVO membership) {
        var vo = of(po);
        vo.setMembership(membership);
        return vo;
    }

    @JsonIgnore
    @Override
    public Long getSpaceId() {
        return id;
    }
}
