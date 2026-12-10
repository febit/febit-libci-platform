/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.project;

import com.fasterxml.jackson.annotation.JsonPropertyOrder;

import org.febit.libci.platform.common.domain.access.Visibility;
import org.febit.libci.platform.jmodel.po.ProjectPO;

@lombok.Getter
@lombok.Setter
@JsonPropertyOrder({
        "visibility",
})
public class ProjectVisibilityVO {

    private Visibility visibility;

    public static ProjectVisibilityVO of(ProjectPO po) {
        var vo = new ProjectVisibilityVO();
        vo.setVisibility(po.getVisibility());
        return vo;
    }
}
