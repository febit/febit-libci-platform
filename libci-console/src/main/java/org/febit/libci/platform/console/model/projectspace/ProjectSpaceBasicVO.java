/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.projectspace;

import com.fasterxml.jackson.annotation.JsonPropertyOrder;

import org.febit.libci.platform.jmodel.po.ProjectSpacePO;

import org.jspecify.annotations.Nullable;

@lombok.Getter
@lombok.Setter
@JsonPropertyOrder({
        "id",
        "name",
})
public class ProjectSpaceBasicVO {

    private Long id;
    @Nullable
    private String name;
    @Nullable
    private String description;

    public static ProjectSpaceBasicVO of(ProjectSpacePO po) {
        var vo = new ProjectSpaceBasicVO();
        vo.setId(po.getId());
        vo.setName(po.getName());
        vo.setDescription(po.getDescription());
        return vo;
    }
}
