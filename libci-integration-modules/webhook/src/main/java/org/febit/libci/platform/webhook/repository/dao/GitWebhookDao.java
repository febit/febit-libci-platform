/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.webhook.repository.dao;

import org.jooq.Configuration;
import org.springframework.stereotype.Repository;

import org.febit.libci.platform.common.jooq.BaseQueryDao;
import org.febit.libci.platform.jmodel.po.GitWebhookPO;
import org.febit.libci.platform.jmodel.record.GitWebhookRecord;
import org.febit.libci.platform.jmodel.table.TGitWebhook;

import org.jspecify.annotations.Nullable;

@Repository
public class GitWebhookDao extends BaseQueryDao<TGitWebhook, GitWebhookPO, Long, GitWebhookRecord> {

    public GitWebhookDao(Configuration conf) {
        super(conf);
    }

    @Nullable
    @Override
    public GitWebhookPO findById(Long id) {
        return findBy(
                T.ID.eq(id),
                T.DELETED_AT.isNull()
        );
    }
}
