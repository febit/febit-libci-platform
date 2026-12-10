/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.repository.dao;

import org.jooq.Configuration;
import org.springframework.stereotype.Repository;

import org.febit.libci.platform.common.jooq.BaseReadWriteDao;
import org.febit.libci.platform.jmodel.po.JobPO;
import org.febit.libci.platform.jmodel.record.JobRecord;
import org.febit.libci.platform.jmodel.table.TJob;

import java.util.List;

@Repository
public class JobDao extends BaseReadWriteDao<TJob, JobPO, Long, JobRecord> {

    public JobDao(Configuration conf) {
        super(conf);
    }

    public List<JobPO> listByIds(List<Long> ids) {
        if (ids.isEmpty()) {
            return List.of();
        }
        return listBy(T.ID.in(ids));
    }
}
