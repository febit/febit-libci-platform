/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.repository.dao;

import org.jooq.Configuration;
import org.springframework.stereotype.Repository;

import org.febit.libci.platform.common.jooq.BaseQueryDao;
import org.febit.libci.platform.jmodel.po.GitRepoPO;
import org.febit.libci.platform.jmodel.record.GitRepoRecord;
import org.febit.libci.platform.jmodel.table.TGitRepo;

import org.jspecify.annotations.Nullable;

import java.util.Collection;
import java.util.List;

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

    public List<GitRepoPO> listByIds(Collection<Long> ids) {
        if (ids.isEmpty()) {
            return List.of();
        }
        return listBy(
                T.ID.in(ids),
                T.DELETED_AT.isNull()
        );
    }
}
