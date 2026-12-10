/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.repository.dao;

import org.jooq.Configuration;
import org.springframework.stereotype.Repository;

import org.febit.libci.platform.common.jooq.BaseQueryDao;
import org.febit.libci.platform.jmodel.po.PipelinePO;
import org.febit.libci.platform.jmodel.record.PipelineRecord;
import org.febit.libci.platform.jmodel.table.TPipeline;

@Repository
public class PipelineDao extends BaseQueryDao<TPipeline, PipelinePO, Long, PipelineRecord> {

    public PipelineDao(Configuration conf) {
        super(conf);
    }
}
