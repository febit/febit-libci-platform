/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository.dao;

import org.febit.common.jooq.IDeleteDao;
import org.jooq.Configuration;
import org.springframework.stereotype.Repository;

import org.febit.libci.platform.common.jooq.BaseReadWriteDao;
import org.febit.libci.platform.jmodel.po.ProjectStarPO;
import org.febit.libci.platform.jmodel.record.ProjectStarRecord;
import org.febit.libci.platform.jmodel.table.TProjectStar;

import java.time.Instant;
import java.util.List;

@Repository
public class ProjectStarDao extends BaseReadWriteDao<TProjectStar, ProjectStarPO, Long, ProjectStarRecord>
        implements IDeleteDao<TProjectStar, ProjectStarPO, Long, ProjectStarRecord> {

    public ProjectStarDao(Configuration conf) {
        super(conf);
    }

    public List<Long> listProjectIdsByAccount(Long accountId) {
        return listFieldBy(
                T.PROJECT_ID,
                T.ACCOUNT_ID.eq(accountId)
        );
    }

    public void deleteByAccountAndProject(Long accountId, Long projectId) {
        deleteBy(
                T.ACCOUNT_ID.eq(accountId),
                T.PROJECT_ID.eq(projectId)
        );
    }

    public void insertIfAbsent(Long accountId, Long projectId) {
        var now = Instant.now();
        dsl().insertInto(T,
                        T.ACCOUNT_ID,
                        T.PROJECT_ID,
                        T.CREATED_AT
                )
                .values(accountId, projectId, now)
                .onConflict(T.ACCOUNT_ID, T.PROJECT_ID)
                .doNothing()
                .execute();
    }
}
