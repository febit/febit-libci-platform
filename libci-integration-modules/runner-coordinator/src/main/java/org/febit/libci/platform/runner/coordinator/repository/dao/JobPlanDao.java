/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.repository.dao;

import org.jooq.Configuration;
import org.springframework.stereotype.Repository;

import org.febit.libci.engine.model.spec.JobSpec;
import org.febit.libci.platform.common.domain.stub.JobStub;
import org.febit.libci.platform.common.jooq.BaseQueryDao;
import org.febit.libci.platform.jmodel.po.JobPlanPO;
import org.febit.libci.platform.jmodel.record.JobPlanRecord;
import org.febit.libci.platform.jmodel.table.TJob;
import org.febit.libci.platform.jmodel.table.TJobPlan;
import org.febit.libci.platform.jmodel.table.TPipeline;

import org.jspecify.annotations.Nullable;

@Repository
public class JobPlanDao extends BaseQueryDao<TJobPlan, JobPlanPO, Long, JobPlanRecord> {

    public JobPlanDao(Configuration conf) {
        super(conf);
    }

    @Nullable
    public JobSpec findSpecBy(JobStub stub) {
        var pipe = TPipeline.PIPELINE;
        return findFieldBy(
                T.SPEC,
                T.PIPELINE_PLAN_ID.eq(dsl()
                        .select(pipe.PLAN_ID)
                        .from(pipe)
                        .where(pipe.ID.eq(stub.pipelineId()))
                ),
                T.IID.eq(stub.jobIid())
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
}
