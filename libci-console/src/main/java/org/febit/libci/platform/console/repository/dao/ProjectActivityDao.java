/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository.dao;

import org.jooq.Configuration;
import org.jooq.impl.DSL;
import org.springframework.stereotype.Repository;

import org.febit.libci.platform.common.jooq.BaseReadWriteDao;
import org.febit.libci.platform.console.model.activity.ProjectActivityFilter;
import org.febit.libci.platform.jmodel.po.ProjectActivityPO;
import org.febit.libci.platform.jmodel.record.ProjectActivityRecord;
import org.febit.libci.platform.jmodel.table.TProjectActivity;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Repository
public class ProjectActivityDao
        extends BaseReadWriteDao<TProjectActivity, ProjectActivityPO, UUID, ProjectActivityRecord> {

    public ProjectActivityDao(Configuration conf) {
        super(conf);
    }

    public List<ProjectActivityPO> keyset(int size, ProjectActivityFilter form) {
        return dsl().selectFrom(T)
                .where(form.toConditions(dsl()))
                .orderBy(T.ID.desc())
                .limit(size + 1)
                .fetchInto(ProjectActivityPO.class);
    }

    /**
     * Day buckets resolve in the DB session time zone; the caller's zero-fill window must use the same zone.
     */
    public Map<LocalDate, Integer> countByDay(Long projectId, Instant from, Instant to) {
        var day = T.CREATED_AT.cast(LocalDate.class);
        return dsl().select(day, DSL.count())
                .from(T)
                .where(DSL.and(
                        T.PROJECT_ID.eq(projectId),
                        T.CREATED_AT.greaterOrEqual(from),
                        T.CREATED_AT.lessThan(to)
                ))
                .groupBy(day)
                .fetchMap(day, DSL.count());
    }
}
