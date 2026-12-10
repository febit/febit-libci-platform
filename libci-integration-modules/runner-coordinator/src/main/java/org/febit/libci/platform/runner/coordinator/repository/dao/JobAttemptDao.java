/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.repository.dao;

import org.jooq.Configuration;
import org.jooq.impl.DSL;
import org.springframework.stereotype.Repository;

import org.febit.libci.platform.common.domain.job.JobAttemptStatus;
import org.febit.libci.platform.common.domain.stub.JobAttemptStub;
import org.febit.libci.platform.common.jooq.BaseQueryDao;
import org.febit.libci.platform.jmodel.po.JobAttemptPO;
import org.febit.libci.platform.jmodel.record.JobAttemptRecord;
import org.febit.libci.platform.jmodel.table.TJobArtifact;
import org.febit.libci.platform.jmodel.table.TJobAttempt;
import org.febit.libci.platform.jmodel.table.TJobPlan;
import org.febit.libci.platform.runner.coordinator.model.artifact.JobArtifactProjection;

import org.jspecify.annotations.Nullable;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

@Repository
public class JobAttemptDao extends BaseQueryDao<TJobAttempt, JobAttemptPO, UUID, JobAttemptRecord> {

    public JobAttemptDao(Configuration conf) {
        super(conf);
    }

    @Nullable
    public JobAttemptPO find(JobAttemptStub attempt) {
        return findBy(Sql.attemptCondition(attempt));
    }

    @Nullable
    public JobAttemptPO findByAttempt(Long jobId, Integer attempt) {
        return findBy(
                T.JOB_ID.eq(jobId),
                T.ATTEMPT.eq(attempt)
        );
    }

    @Nullable
    public JobAttemptStatus findStatusByAttempt(Long jobId, Integer attempt) {
        return findFieldBy(
                T.STATUS,
                T.JOB_ID.eq(jobId),
                T.ATTEMPT.eq(attempt)
        );
    }

    public List<JobArtifactProjection> listForDependencyArtifacts(
            Long pipelineId,
            Integer stageIid,
            Collection<Integer> jobIids
    ) {
        var art = TJobArtifact.JOB_ARTIFACT;
        var plan = TJobPlan.JOB_PLAN;

        var iidLimit = T.STAGE_IID.lessThan(stageIid);
        if (!jobIids.isEmpty()) {
            iidLimit = DSL.or(iidLimit, T.JOB_IID.in(jobIids));
        }

        return dsl().select(
                        T.ID.as("id"),
                        T.JOB_ID.as("jobId"),
                        T.JOB_IID.as("jobIid"),
                        T.STAGE_IID.as("stageIid"),
                        T.PIPELINE_ID.as("pipelineId"),
                        T.ATTEMPT.as("attempt"),
                        art.SIZE.as("size"),
                        art.FILE_NAME.as("fileName"),
                        art.DOTENV_REPORTS.as("dotenvReports"),
                        plan.NAME.as("jobName")
                )
                .from(T)
                .join(plan).on(plan.ID.eq(T.JOB_PLAN_ID))
                .join(art).on(art.JOB_ATTEMPT_ID.eq(T.ID))
                .where(
                        T.PIPELINE_ID.eq(pipelineId),
                        iidLimit,
                        T.LATEST.isTrue()
                )
                .fetchInto(JobArtifactProjection.class);
    }
}
