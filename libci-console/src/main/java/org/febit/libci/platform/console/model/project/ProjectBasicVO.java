/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.project;

import com.fasterxml.jackson.annotation.JsonPropertyOrder;

import org.febit.libci.platform.jmodel.po.ProjectPO;

import org.jspecify.annotations.Nullable;

@lombok.Getter
@lombok.Setter
@JsonPropertyOrder({
        "name",
        "description",
})
public class ProjectBasicVO {

    @Nullable
    private String name;
    @Nullable
    private String description;

    public static ProjectBasicVO of(ProjectPO po) {
        var vo = new ProjectBasicVO();
        vo.setName(po.getName());
        vo.setDescription(po.getDescription());
        return vo;
    }
}
