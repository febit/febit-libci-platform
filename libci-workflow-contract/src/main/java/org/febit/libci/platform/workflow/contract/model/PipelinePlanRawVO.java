/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.contract.model;

import org.febit.libci.engine.model.plan.JobPlan;
import org.febit.libci.engine.model.plan.JobRelation;
import org.febit.libci.engine.model.plan.PipelinePlan;

import java.util.List;

@lombok.Getter
@lombok.Setter
public class PipelinePlanRawVO {

    List<StagePlanVO> stages;
    List<JobPlan> jobs;
    List<JobRelation> relations;

    public static PipelinePlanRawVO of(PipelinePlan plan) {
        var vo = new PipelinePlanRawVO();
        vo.stages = StagePlanVO.ofList(plan.stages());
        vo.jobs = plan.jobs();
        vo.relations = plan.relations();
        return vo;
    }
}
