/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.projectspace;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;

import org.febit.libci.platform.common.domain.access.Visibility;
import org.febit.libci.platform.console.model.aware.SpaceMembershipAware;
import org.febit.libci.platform.jmodel.po.ProjectSpacePO;

import io.swagger.v3.oas.annotations.media.Schema;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.List;

@lombok.Getter
@lombok.Setter
@JsonPropertyOrder({
        "id",
        "name",
})
public class ProjectSpaceVO implements SpaceMembershipAware {

    private Long id;
    private String name;
    private String path;
    private String fullPath;
    @Nullable
    private Long parentId;
    private Visibility visibility;
    private int avatarRevision;
    private String description;
    @Nullable
    private List<Long> parentIds;
    private Instant createdAt;
    private Instant updatedAt;
    private String createdBy;
    private String updatedBy;
    @Nullable
    private Instant deletedAt;
    @Nullable
    private String deletedBy;
    @Schema(description = "Filled for every caller; non-members and visibility-only spaces get an empty-role identity")
    @Nullable
    private ProjectSpaceMembershipVO membership;

    public static ProjectSpaceVO of(ProjectSpacePO po) {
        var vo = new ProjectSpaceVO();
        vo.setId(po.getId());
        vo.setName(po.getName());
        vo.setPath(po.getPath());
        vo.setFullPath(po.getFullPath());
        vo.setParentId(po.getParentId());
        vo.setVisibility(po.getVisibility());
        vo.setAvatarRevision(po.getAvatarRevision());
        vo.setDescription(po.getDescription());
        vo.setParentIds(po.getParentIds() == null ? null : List.of(po.getParentIds()));
        vo.setCreatedAt(po.getCreatedAt());
        vo.setUpdatedAt(po.getUpdatedAt());
        vo.setCreatedBy(po.getCreatedBy());
        vo.setUpdatedBy(po.getUpdatedBy());
        vo.setDeletedAt(po.getDeletedAt());
        vo.setDeletedBy(po.getDeletedBy());
        return vo;
    }

    public static ProjectSpaceVO of(ProjectSpacePO po, ProjectSpaceMembershipVO membership) {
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
