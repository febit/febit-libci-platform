/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository.dao;

import org.jooq.Configuration;
import org.jooq.impl.DSL;
import org.springframework.stereotype.Repository;

import org.febit.libci.platform.common.domain.job.JobAttemptStatus;
import org.febit.libci.platform.common.jooq.BaseQueryDao;
import org.febit.libci.platform.jmodel.po.JobAttemptPO;
import org.febit.libci.platform.jmodel.record.JobAttemptRecord;
import org.febit.libci.platform.jmodel.table.TJobAttempt;

import org.jspecify.annotations.Nullable;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

@Repository
public class JobAttemptDao extends BaseQueryDao<TJobAttempt, JobAttemptPO, UUID, JobAttemptRecord> {

    public JobAttemptDao(Configuration conf) {
        super(conf);
    }

    public List<JobAttemptPO> listLatestByPipelineId(Long pipelineId) {
        return listBy(
                T.PIPELINE_ID.eq(pipelineId),
                T.LATEST.isTrue()
        );
    }

    @Nullable
    public Long findProjectIdById(UUID id) {
        return findFieldBy(
                T.PROJECT_ID,
                T.ID.eq(id)
        );
    }

    @Nullable
    public JobAttemptStatus findStatusByJobIdAndAttempt(Long jobId, Integer attempt) {
        return findFieldBy(
                T.STATUS,
                DSL.and(
                        T.JOB_ID.eq(jobId),
                        T.ATTEMPT.eq(attempt)
                )
        );
    }

    public List<JobAttemptPO> listByJobId(Long jobId) {
        return listBy(T.JOB_ID.eq(jobId));
    }

    public List<JobAttemptPO> listLatestByJobIds(Collection<Long> jobIds) {
        if (jobIds.isEmpty()) {
            return List.of();
        }
        return listBy(
                T.JOB_ID.in(jobIds),
                T.LATEST.isTrue()
        );
    }

    @Nullable
    public JobAttemptPO findByJobIdAndAttempt(Long jobId, Integer attempt) {
        return findBy(DSL.and(
                T.JOB_ID.eq(jobId),
                T.ATTEMPT.eq(attempt)
        ));
    }
}
