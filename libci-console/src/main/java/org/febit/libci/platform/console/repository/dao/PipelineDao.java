/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository.dao;

import org.jooq.Configuration;
import org.jooq.impl.DSL;
import org.springframework.stereotype.Repository;

import org.febit.libci.platform.common.domain.pipeline.PipelineStatus;
import org.febit.libci.platform.common.jooq.BaseQueryDao;
import org.febit.libci.platform.console.model.pipeline.PipelineAdminFilter;
import org.febit.libci.platform.jmodel.po.PipelinePO;
import org.febit.libci.platform.jmodel.record.PipelineRecord;
import org.febit.libci.platform.jmodel.table.TPipeline;

import org.jspecify.annotations.Nullable;

import java.util.Collection;
import java.util.List;
import java.util.Map;

@Repository
public class PipelineDao extends BaseQueryDao<TPipeline, PipelinePO, Long, PipelineRecord> {

    public PipelineDao(Configuration conf) {
        super(conf);
    }

    public List<PipelinePO> keyset(int size, PipelineAdminFilter form) {
        return dsl().selectFrom(T)
                .where(form.toConditions(dsl()))
                .orderBy(T.ID.desc())
                .limit(size + 1)
                .fetchInto(PipelinePO.class);
    }

    @Nullable
    public Long findProjectIdById(Long id) {
        return findFieldBy(
                T.PROJECT_ID,
                T.ID.eq(id)
        );
    }

    public List<PipelinePO> listByPlanIds(Collection<Long> planIds) {
        if (planIds.isEmpty()) {
            return List.of();
        }
        return dsl()
                .selectFrom(T)
                .where(T.PLAN_ID.in(planIds))
                .orderBy(T.PLAN_ID, T.IID)
                .fetchInto(PipelinePO.class);
    }

    public Map<PipelineStatus, Integer> countByStatus(Long projectId, @Nullable Collection<Long> gitRepoIds) {
        var condition = T.PROJECT_ID.eq(projectId);
        if (gitRepoIds != null && !gitRepoIds.isEmpty()) {
            condition = DSL.and(condition, T.GIT_REPO_ID.in(gitRepoIds));
        }
        return dsl().select(T.STATUS, DSL.count())
                .from(T)
                .where(condition)
                .groupBy(T.STATUS)
                .fetchMap(T.STATUS, DSL.count());
    }
}
