/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository.dao;

import org.jooq.Configuration;
import org.springframework.stereotype.Repository;

import org.febit.libci.platform.common.jooq.BaseReadWriteDao;
import org.febit.libci.platform.console.model.git.GitEventLogFilter;
import org.febit.libci.platform.jmodel.po.GitEventLogPO;
import org.febit.libci.platform.jmodel.record.GitEventLogRecord;
import org.febit.libci.platform.jmodel.table.TGitEventLog;

import java.util.List;
import java.util.UUID;

@Repository
public class GitEventLogDao
        extends BaseReadWriteDao<TGitEventLog, GitEventLogPO, UUID, GitEventLogRecord> {

    public GitEventLogDao(Configuration conf) {
        super(conf);
    }

    public List<GitEventLogPO> keyset(int size, GitEventLogFilter form) {
        return dsl().selectFrom(T)
                .where(form.toConditions(dsl()))
                .orderBy(T.ID.desc())
                .limit(size + 1)
                .fetchInto(GitEventLogPO.class);
    }
}
