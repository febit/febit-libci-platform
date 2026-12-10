/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository.dao;

import org.jooq.Configuration;
import org.springframework.stereotype.Repository;

import org.febit.libci.platform.common.jooq.BaseQueryDao;
import org.febit.libci.platform.jmodel.po.StagePO;
import org.febit.libci.platform.jmodel.record.StageRecord;
import org.febit.libci.platform.jmodel.table.TStage;

import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.UUID;

@Repository
public class StageDao extends BaseQueryDao<TStage, StagePO, UUID, StageRecord> {

    public StageDao(Configuration conf) {
        super(conf);
    }

    @Nullable
    public Long findProjectIdById(UUID id) {
        return findFieldBy(
                T.PROJECT_ID,
                T.ID.eq(id)
        );
    }

    public List<StagePO> listByPipelineId(Long pipelineId) {
        return listBy(
                T.PIPELINE_ID.eq(pipelineId)
        );
    }

    public List<StagePO> listByPipelineIds(List<Long> pipelineIds) {
        if (pipelineIds.isEmpty()) {
            return List.of();
        }
        return listBy(
                T.PIPELINE_ID.in(pipelineIds)
        );
    }
}
