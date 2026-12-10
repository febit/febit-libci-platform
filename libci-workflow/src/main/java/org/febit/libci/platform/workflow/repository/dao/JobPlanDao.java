/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.repository.dao;

import org.jooq.Configuration;
import org.springframework.stereotype.Repository;

import org.febit.libci.platform.common.domain.job.JobAttrs;
import org.febit.libci.platform.common.jooq.BaseReadWriteDao;
import org.febit.libci.platform.jmodel.po.JobPlanPO;
import org.febit.libci.platform.jmodel.record.JobPlanRecord;
import org.febit.libci.platform.jmodel.table.TJob;
import org.febit.libci.platform.jmodel.table.TJobPlan;

import org.jspecify.annotations.Nullable;

import java.util.List;

@Repository
public class JobPlanDao extends BaseReadWriteDao<TJobPlan, JobPlanPO, Long, JobPlanRecord> {

    public JobPlanDao(Configuration conf) {
        super(conf);
    }

    public List<JobPlanPO> listByIds(List<Long> ids) {
        if (ids.isEmpty()) {
            return List.of();
        }
        return listBy(T.ID.in(ids));
    }

    public List<JobPlanPO> listByPipelinePlanId(Long planId) {
        return dsl().selectFrom(T)
                .where(T.PIPELINE_PLAN_ID.eq(planId))
                .orderBy(T.IID.asc())
                .fetch(mapper());
    }

    @Nullable
    public JobAttrs findOptionsByJobId(Long jobId) {
        var job = TJob.JOB;
        return findFieldBy(
                T.ATTRS,
                T.ID.eq(dsl()
                        .select(job.JOB_PLAN_ID)
                        .from(job)
                        .where(job.ID.eq(jobId))
                )
        );
    }
}
