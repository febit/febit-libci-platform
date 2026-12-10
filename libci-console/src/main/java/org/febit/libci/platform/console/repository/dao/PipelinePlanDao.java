/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository.dao;

import org.jooq.Configuration;
import org.springframework.stereotype.Repository;

import org.febit.libci.platform.common.jooq.BaseQueryDao;
import org.febit.libci.platform.jmodel.po.PipelinePlanPO;
import org.febit.libci.platform.jmodel.record.PipelinePlanRecord;
import org.febit.libci.platform.jmodel.table.TPipeline;
import org.febit.libci.platform.jmodel.table.TPipelinePlan;

import org.jspecify.annotations.Nullable;

import java.util.Collection;
import java.util.List;

@Repository
public class PipelinePlanDao extends BaseQueryDao<TPipelinePlan, PipelinePlanPO, Long, PipelinePlanRecord> {

    public PipelinePlanDao(Configuration conf) {
        super(conf);
    }

    @Nullable
    @Override
    public PipelinePlanPO findById(Long id) {
        return findBy(T.ID.eq(id));
    }

    public List<PipelinePlanPO> listByIds(Collection<Long> ids) {
        if (ids.isEmpty()) {
            return List.of();
        }
        return listBy(T.ID.in(ids));
    }

    @Nullable
    public Long findProjectIdById(Long id) {
        return findFieldBy(
                T.PROJECT_ID,
                T.ID.eq(id)
        );
    }

    @Nullable
    public PipelinePlanPO findByPipelineId(Long pipelineId) {
        return findBy(T.ID.in(
                dsl().select(TPipeline.PIPELINE.PLAN_ID)
                        .from(TPipeline.PIPELINE)
                        .where(TPipeline.PIPELINE.ID.eq(pipelineId))
        ));
    }

    public List<PipelinePlanPO> listByEventIds(Long gitRepoId, Collection<String> eventIds) {
        if (eventIds.isEmpty()) {
            return List.of();
        }
        return listBy(
                T.GIT_REPO_ID.eq(gitRepoId),
                T.EVENT_ID.in(eventIds)
        );
    }

    @Nullable
    public PipelinePlanPO findByEventId(Long gitRepoId, String eventId) {
        if (eventId == null) {
            // Manually triggered plans have no event_id; must never match a "EVENT_ID IS NULL" manual plan.
            return null;
        }
        return findBy(T.GIT_REPO_ID.eq(gitRepoId), T.EVENT_ID.eq(eventId));
    }
}
