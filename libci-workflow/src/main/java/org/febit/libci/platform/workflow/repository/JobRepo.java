/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.repository;

import org.febit.lang.Tuple2;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import org.febit.libci.platform.jmodel.po.JobPO;
import org.febit.libci.platform.jmodel.po.JobPlanPO;
import org.febit.libci.platform.jmodel.po.PipelinePO;
import org.febit.libci.platform.workflow.repository.dao.JobDao;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Repository
@lombok.RequiredArgsConstructor
public class JobRepo {

    private final JobDao dao;

    @Transactional(rollbackFor = Exception.class)
    public List<Tuple2<JobPlanPO, JobPO>> create(PipelinePO pipe, List<JobPlanPO> plans) {
        var pos = new ArrayList<JobPO>(plans.size());
        var tuples = new ArrayList<Tuple2<JobPlanPO, JobPO>>(plans.size());
        for (var plan : plans) {
            var po = construct(pipe, plan);
            pos.add(po);
            tuples.add(Tuple2.of(plan, po));
        }
        dao.insert(pos);
        return tuples;
    }

    private JobPO construct(PipelinePO pipe, JobPlanPO plan) {
        var po = new JobPO();
        po.setProjectId(pipe.getProjectId());
        po.setGitRepoId(pipe.getGitRepoId());
        po.setPipelineId(pipe.getId());
        po.setPipelinePlanId(plan.getPipelinePlanId());
        po.setJobPlanId(plan.getId());
        po.setIid(plan.getIid());
        // Name snapshot: job_plan may be gone, the run record must stay self-describing.
        po.setName(plan.getName());
        po.setStageIid(plan.getStageIid());
        po.setStageName(plan.getStage());
        po.setCreatedAt(Instant.now());
        return po;
    }
}
