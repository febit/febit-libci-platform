/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.project;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;

import org.febit.libci.platform.common.domain.access.Visibility;
import org.febit.libci.platform.console.model.aware.ProjectMembershipAware;
import org.febit.libci.platform.console.model.aware.ProjectSpaceAware;
import org.febit.libci.platform.console.model.aware.ProjectStarAware;
import org.febit.libci.platform.console.model.lite.ProjectSpaceLiteVO;
import org.febit.libci.platform.jmodel.po.ProjectPO;

import io.swagger.v3.oas.annotations.media.Schema;
import org.jspecify.annotations.Nullable;

import java.time.Instant;

@lombok.Getter
@lombok.Setter
@JsonPropertyOrder({
        "id",
        "name",
})
public class ProjectVO implements ProjectMembershipAware, ProjectStarAware, ProjectSpaceAware {

    private Long id;
    private String name;
    private String path;
    private String fullPath;
    private Long spaceId;
    private Long rootSpaceId;
    private Visibility visibility;
    private Boolean archived;
    private int avatarRevision;
    private String description;
    private Instant createdAt;
    private Instant updatedAt;
    private String createdBy;
    private String updatedBy;
    @Nullable
    private Instant deletedAt;
    @Nullable
    private String deletedBy;
    @Schema(
            description = "Filled for every caller; non-members and visibility-only projects get empty roles"
    )
    @Nullable
    private ProjectMembershipVO membership;
    @Nullable
    private ProjectSpaceLiteVO space;
    private Boolean starred;

    public static ProjectVO of(ProjectPO po) {
        var vo = new ProjectVO();
        vo.setId(po.getId());
        vo.setName(po.getName());
        vo.setPath(po.getPath());
        vo.setFullPath(po.getFullPath());
        vo.setSpaceId(po.getSpaceId());
        vo.setRootSpaceId(po.getRootSpaceId());
        vo.setVisibility(po.getVisibility());
        vo.setArchived(po.getArchived());
        vo.setAvatarRevision(po.getAvatarRevision());
        vo.setDescription(po.getDescription());
        vo.setCreatedAt(po.getCreatedAt());
        vo.setUpdatedAt(po.getUpdatedAt());
        vo.setCreatedBy(po.getCreatedBy());
        vo.setUpdatedBy(po.getUpdatedBy());
        vo.setDeletedAt(po.getDeletedAt());
        vo.setDeletedBy(po.getDeletedBy());
        return vo;
    }

    public static ProjectVO of(ProjectPO po, ProjectMembershipVO membership) {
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
