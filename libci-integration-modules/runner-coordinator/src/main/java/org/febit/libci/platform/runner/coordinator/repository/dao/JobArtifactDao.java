/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.repository.dao;

import org.jooq.Configuration;
import org.springframework.stereotype.Repository;

import org.febit.libci.platform.common.domain.stub.JobAttemptStub;
import org.febit.libci.platform.common.jooq.BaseReadWriteDao;
import org.febit.libci.platform.jmodel.po.JobArtifactPO;
import org.febit.libci.platform.jmodel.record.JobArtifactRecord;
import org.febit.libci.platform.jmodel.table.TJobArtifact;

import org.jspecify.annotations.Nullable;

import java.util.UUID;

@Repository
public class JobArtifactDao extends BaseReadWriteDao<TJobArtifact, JobArtifactPO, UUID, JobArtifactRecord> {

    public JobArtifactDao(Configuration conf) {
        super(conf);
    }

    @Nullable
    public JobArtifactPO find(JobAttemptStub attempt) {
        return findBy(
                T.JOB_ATTEMPT_ID.eq(Sql.attemptIdOf(attempt))
        );
    }
}
