/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model.lite;

import com.fasterxml.jackson.annotation.JsonPropertyOrder;

import org.febit.libci.platform.jmodel.po.JobPlanPO;


@lombok.Getter
@lombok.Setter
@JsonPropertyOrder({
        "id",
        "iid",
        "name",
        "slug",
})
public class JobPlanLiteVO {

    private Long id;
    private Integer iid;
    private Long pipelinePlanId;
    private Long gitRepoId;
    private String name;
    private String slug;
    private Integer stageIid;
    private String stage;

    public static JobPlanLiteVO of(JobPlanPO po) {
        var vo = new JobPlanLiteVO();
        vo.setId(po.getId());
        vo.setIid(po.getIid());
        vo.setPipelinePlanId(po.getPipelinePlanId());
        vo.setGitRepoId(po.getGitRepoId());
        vo.setName(po.getName());
        vo.setSlug(po.getSlug());
        vo.setStageIid(po.getStageIid());
        vo.setStage(po.getStage());
        return vo;
    }
}
