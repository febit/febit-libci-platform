/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.webhook.repository.dao;

import org.jooq.Configuration;
import org.springframework.stereotype.Repository;

import org.febit.libci.platform.common.jooq.BaseReadWriteDao;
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

    public List<GitEventLogPO> listByWebhookId(Long webhookId, int limit) {
        return dsl()
                .selectFrom(T)
                .where(T.WEBHOOK_ID.eq(webhookId))
                .orderBy(T.ID.desc())
                .limit(limit)
                .fetchInto(GitEventLogPO.class);
    }
}
