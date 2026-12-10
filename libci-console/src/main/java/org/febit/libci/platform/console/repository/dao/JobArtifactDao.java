/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository.dao;

import org.jooq.Configuration;
import org.jooq.impl.DSL;
import org.springframework.stereotype.Repository;

import org.febit.libci.platform.common.jooq.BaseQueryDao;
import org.febit.libci.platform.jmodel.po.JobArtifactPO;
import org.febit.libci.platform.jmodel.record.JobArtifactRecord;
import org.febit.libci.platform.jmodel.table.TJobArtifact;

import java.util.List;
import java.util.UUID;

@Repository
public class JobArtifactDao extends BaseQueryDao<TJobArtifact, JobArtifactPO, UUID, JobArtifactRecord> {

    public JobArtifactDao(Configuration conf) {
        super(conf);
    }

    public List<JobArtifactPO> listByJobIdAndAttempt(Long jobId, int attempt) {
        return listBy(DSL.and(
                T.JOB_ID.eq(jobId),
                T.JOB_ATTEMPT.eq(attempt)
        ));
    }
}
