/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.repository.dao;

import org.jooq.Configuration;
import org.springframework.stereotype.Repository;

import org.febit.libci.platform.common.jooq.BaseReadWriteDao;
import org.febit.libci.platform.jmodel.po.PipelinePlanPO;
import org.febit.libci.platform.jmodel.record.PipelinePlanRecord;
import org.febit.libci.platform.jmodel.table.TPipelinePlan;

import org.jspecify.annotations.Nullable;


@Repository
public class PipelinePlanDao extends BaseReadWriteDao<TPipelinePlan, PipelinePlanPO, Long, PipelinePlanRecord> {

    public PipelinePlanDao(Configuration conf) {
        super(conf);
    }

    /**
     * A conflict on {@code (git_repo_id, event_id)} leaves the id null: that is the only signal telling the caller
     * this attempt lost the race, and only the winner may write job plans.
     */
    @Override
    public void insert(PipelinePlanPO po) {
        if (po.getEventId() == null) {
            super.insert(po);
            return;
        }
        po.setId(dsl().insertInto(T)
                .set(po.toRecord())
                .onConflict(T.GIT_REPO_ID, T.EVENT_ID)
                .doNothing()
                .returning(T.ID)
                .fetchOne(T.ID));
    }

    @Nullable
    public PipelinePlanPO findByEventId(Long gitRepoId, String eventId) {
        return findBy(
                T.GIT_REPO_ID.eq(gitRepoId),
                T.EVENT_ID.eq(eventId)
        );
    }
}
