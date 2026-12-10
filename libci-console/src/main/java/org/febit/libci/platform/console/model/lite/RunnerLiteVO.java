/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.lite;

import com.fasterxml.jackson.annotation.JsonPropertyOrder;

import org.febit.libci.platform.common.domain.runner.RunnerScope;
import org.febit.libci.platform.jmodel.po.RunnerPO;

import org.jspecify.annotations.Nullable;

import java.util.List;

@lombok.Getter
@lombok.Setter
@JsonPropertyOrder({
        "id",
        "name",
})
public class RunnerLiteVO {

    private Long id;
    private String name;
    private RunnerScope scope;
    private Boolean locked;
    private Boolean enabled;
    @Nullable
    private List<String> tags;

    public static RunnerLiteVO of(RunnerPO po) {
        var vo = new RunnerLiteVO();
        vo.setId(po.getId());
        vo.setName(po.getName());
        vo.setScope(po.getScope());
        vo.setLocked(po.getLocked());
        vo.setEnabled(po.getEnabled());
        vo.setTags(po.getTags());
        return vo;
    }
}
