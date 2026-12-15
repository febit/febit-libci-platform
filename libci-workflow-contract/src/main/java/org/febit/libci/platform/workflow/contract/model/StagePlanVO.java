/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.contract.model;

import com.fasterxml.jackson.annotation.JsonPropertyOrder;

import org.febit.libci.engine.model.plan.StagePlan;

import org.jspecify.annotations.Nullable;

import java.util.List;

@lombok.Getter
@lombok.Setter
@JsonPropertyOrder({
        "iid",
        "name",
        "slug",
})
public class StagePlanVO {

    private Integer iid;
    private String name;
    private String slug;

    public static StagePlanVO of(StagePlan plan) {
        var vo = new StagePlanVO();
        vo.setIid(plan.iid());
        vo.setName(plan.name());
        vo.setSlug(plan.slug());
        return vo;
    }

    public static @Nullable List<StagePlanVO> ofList(@Nullable List<StagePlan> plans) {
        if (plans == null) {
            return null;
        }
        return plans.stream()
                .map(StagePlanVO::of)
                .toList();
    }
}
