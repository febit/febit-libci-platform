/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.repository.dao;

import org.jooq.Configuration;
import org.springframework.stereotype.Repository;

import org.febit.libci.platform.common.jooq.BaseReadWriteDao;
import org.febit.libci.platform.jmodel.po.GitInstancePO;
import org.febit.libci.platform.jmodel.record.GitInstanceRecord;
import org.febit.libci.platform.jmodel.table.TGitInstance;

import org.jspecify.annotations.Nullable;


@Repository
public class GitInstanceDao extends BaseReadWriteDao<TGitInstance, GitInstancePO, Long, GitInstanceRecord> {

    public GitInstanceDao(Configuration conf) {
        super(conf);
    }

    @Nullable
    @Override
    public GitInstancePO findById(Long id) {
        return findBy(
                T.ID.eq(id),
                T.DELETED_AT.isNull()
        );
    }
}
