/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository.dao;

import org.jooq.Configuration;
import org.springframework.stereotype.Repository;

import org.febit.libci.platform.common.jooq.BaseQueryDao;
import org.febit.libci.platform.console.model.job.JobAdminFilter;
import org.febit.libci.platform.jmodel.po.JobPO;
import org.febit.libci.platform.jmodel.record.JobRecord;
import org.febit.libci.platform.jmodel.table.TJob;

import org.jspecify.annotations.Nullable;

import java.util.List;

@Repository
public class JobDao extends BaseQueryDao<TJob, JobPO, Long, JobRecord> {

    public JobDao(Configuration conf) {
        super(conf);
    }

    public List<JobPO> keyset(int size, JobAdminFilter form) {
        return dsl().selectFrom(T)
                .where(form.toConditions(dsl()))
                .orderBy(T.ID.desc())
                .limit(size + 1)
                .fetchInto(JobPO.class);
    }

    @Nullable
    public Long findProjectIdById(Long id) {
        return findFieldBy(
                T.PROJECT_ID,
                T.ID.eq(id)
        );
    }

    @Nullable
    @Override
    public JobPO findById(Long id) {
        return findBy(T.ID.eq(id));
    }
}
