/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.project;

import com.fasterxml.jackson.annotation.JsonPropertyOrder;

import org.febit.libci.platform.jmodel.po.ProjectPO;

@lombok.Getter
@lombok.Setter
@JsonPropertyOrder({
        "path",
})
public class ProjectPathVO {

    private String path;

    public static ProjectPathVO of(ProjectPO po) {
        var vo = new ProjectPathVO();
        vo.setPath(po.getPath());
        return vo;
    }
}
