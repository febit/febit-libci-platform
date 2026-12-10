/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.projectspace;

import com.fasterxml.jackson.annotation.JsonPropertyOrder;

import org.febit.libci.platform.common.domain.access.ProjectSpaceRole;
import org.febit.libci.platform.jmodel.po.ProjectSpaceMemberPO;

import org.jspecify.annotations.Nullable;

import java.time.Instant;

@lombok.Getter
@lombok.Setter
@JsonPropertyOrder({
        "id",
})
public class ProjectSpaceMemberVO {

    private Long id;
    private Long spaceId;
    private Long accountId;
    @Nullable
    private ProjectSpaceRole role;
    private Instant createdAt;
    private Instant updatedAt;

    public static ProjectSpaceMemberVO of(ProjectSpaceMemberPO po) {
        var vo = new ProjectSpaceMemberVO();
        vo.setId(po.getId());
        vo.setSpaceId(po.getSpaceId());
        vo.setAccountId(po.getAccountId());
        vo.setRole(po.getRole() == null ? null : ProjectSpaceRole.of(po.getRole()));
        vo.setCreatedAt(po.getCreatedAt());
        vo.setUpdatedAt(po.getUpdatedAt());
        return vo;
    }
}
