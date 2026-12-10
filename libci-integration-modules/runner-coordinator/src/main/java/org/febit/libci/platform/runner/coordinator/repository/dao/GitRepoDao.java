/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.repository.dao;

import org.jooq.Configuration;
import org.springframework.stereotype.Repository;

import org.febit.libci.platform.common.jooq.BaseQueryDao;
import org.febit.libci.platform.jmodel.po.GitRepoPO;
import org.febit.libci.platform.jmodel.record.GitRepoRecord;
import org.febit.libci.platform.jmodel.table.TGitRepo;

import org.jspecify.annotations.Nullable;


@Repository
public class GitRepoDao extends BaseQueryDao<TGitRepo, GitRepoPO, Long, GitRepoRecord> {

    public GitRepoDao(Configuration conf) {
        super(conf);
    }

    @Nullable
    @Override
    public GitRepoPO findById(Long id) {
        return findBy(
                T.ID.eq(id),
                T.DELETED_AT.isNull()
        );
    }
}
