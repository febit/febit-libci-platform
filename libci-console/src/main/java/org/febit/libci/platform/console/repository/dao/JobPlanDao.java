/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository.dao;

import org.jooq.Configuration;
import org.springframework.stereotype.Repository;

import org.febit.libci.platform.common.jooq.BaseQueryDao;
import org.febit.libci.platform.jmodel.po.JobPlanPO;
import org.febit.libci.platform.jmodel.record.JobPlanRecord;
import org.febit.libci.platform.jmodel.table.TJob;
import org.febit.libci.platform.jmodel.table.TJobPlan;

import org.jspecify.annotations.Nullable;

import java.util.List;

@Repository
public class JobPlanDao extends BaseQueryDao<TJobPlan, JobPlanPO, Long, JobPlanRecord> {

    public JobPlanDao(Configuration conf) {
        super(conf);
    }

    @Nullable
    @Override
    public JobPlanPO findById(Long id) {
        return findBy(T.ID.eq(id));
    }

    @Nullable
    public Long findProjectIdById(Long id) {
        return findFieldBy(
                T.PROJECT_ID,
                T.ID.eq(id)
        );
    }

    @Nullable
    public JobPlanPO findByJobId(Long jobId) {
        var job = TJob.JOB;
        return findBy(T.ID.in(
                dsl().select(job.JOB_PLAN_ID)
                        .from(job)
                        .where(job.ID.eq(jobId))
        ));
    }

    public List<JobPlanPO> listByPipelinePlanId(Long pipelinePlanId) {
        return listBy(T.PIPELINE_PLAN_ID.eq(pipelinePlanId));
    }
}
