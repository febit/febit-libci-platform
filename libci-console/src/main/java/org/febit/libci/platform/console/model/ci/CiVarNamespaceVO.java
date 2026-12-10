/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.ci;

import com.fasterxml.jackson.annotation.JsonPropertyOrder;

import org.febit.libci.platform.jmodel.po.CiVarNamespacePO;

import org.jspecify.annotations.Nullable;

import java.time.Instant;

@lombok.Getter
@lombok.Setter
@JsonPropertyOrder({
        "id",
        "name",
})
public class CiVarNamespaceVO {

    private Long id;
    private Long projectId;
    private String name;
    private String tier;
    private Boolean isProtected;
    private Boolean requireApproval;
    @Nullable
    private Instant autoStopAt;
    @Nullable
    private String description;
    private Instant createdAt;
    private Instant updatedAt;
    private String createdBy;
    private String updatedBy;

    public static CiVarNamespaceVO of(CiVarNamespacePO po) {
        var vo = new CiVarNamespaceVO();
        vo.setId(po.getId());
        vo.setProjectId(po.getProjectId());
        vo.setName(po.getName());
        vo.setTier(po.getTier());
        vo.setIsProtected(po.getProtected());
        vo.setRequireApproval(po.getRequireApproval());
        vo.setAutoStopAt(po.getAutoStopAt());
        vo.setDescription(po.getDescription());
        vo.setCreatedAt(po.getCreatedAt());
        vo.setUpdatedAt(po.getUpdatedAt());
        vo.setCreatedBy(po.getCreatedBy());
        vo.setUpdatedBy(po.getUpdatedBy());
        return vo;
    }
}
