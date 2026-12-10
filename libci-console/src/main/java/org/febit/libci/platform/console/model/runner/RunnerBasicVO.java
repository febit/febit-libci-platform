/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.runner;

import com.fasterxml.jackson.annotation.JsonPropertyOrder;

import org.febit.libci.platform.common.domain.runner.RunnerAccessLevel;
import org.febit.libci.platform.jmodel.po.RunnerPO;

import org.jspecify.annotations.Nullable;

import java.util.List;

@lombok.Getter
@lombok.Setter
@JsonPropertyOrder({
        "id",
        "name",
})
public class RunnerBasicVO {

    private Long id;
    @Nullable
    private String name;
    @Nullable
    private RunnerAccessLevel accessLevel;
    private Boolean runUntagged;
    @Nullable
    private Integer timeoutMaxSec;
    @Nullable
    private String description;
    @Nullable
    private List<String> tags;

    public static RunnerBasicVO of(RunnerPO po) {
        var vo = new RunnerBasicVO();
        vo.setId(po.getId());
        vo.setName(po.getName());
        vo.setAccessLevel(po.getAccessLevel());
        vo.setRunUntagged(po.getRunUntagged());
        vo.setTimeoutMaxSec(po.getTimeoutMaxSec());
        vo.setDescription(po.getDescription());
        vo.setTags(po.getTags());
        return vo;
    }
}
