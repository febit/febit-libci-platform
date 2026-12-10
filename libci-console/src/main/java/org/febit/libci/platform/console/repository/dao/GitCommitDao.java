/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository.dao;

import org.jooq.Configuration;
import org.jooq.impl.DSL;
import org.springframework.stereotype.Repository;

import org.febit.libci.platform.common.jooq.BaseQueryDao;
import org.febit.libci.platform.jmodel.po.GitCommitPO;
import org.febit.libci.platform.jmodel.record.GitCommitRecord;
import org.febit.libci.platform.jmodel.table.TGitCommit;

import org.jspecify.annotations.Nullable;

import java.util.Collection;
import java.util.List;
import java.util.Map;

@Repository
public class GitCommitDao extends BaseQueryDao<TGitCommit, GitCommitPO, Long, GitCommitRecord> {

    public GitCommitDao(Configuration conf) {
        super(conf);
    }

    @Nullable
    @Override
    public GitCommitPO findById(Long id) {
        return findBy(T.ID.eq(id));
    }

    public List<GitCommitPO> listByIds(Collection<Long> ids) {
        if (ids.isEmpty()) {
            return List.of();
        }
        return listBy(T.ID.in(ids));
    }

    public List<GitCommitPO> listByPairs(Map<Long, ? extends Collection<String>> repoIdToShas) {
        var conditions = repoIdToShas.entrySet().stream()
                .flatMap(e -> e.getValue().stream()
                        .map(sha -> DSL.and(
                                T.REPO_ID.eq(e.getKey()),
                                T.SHA.eq(sha)
                        )))
                .toList();
        if (conditions.isEmpty()) {
            return List.of();
        }
        return listBy(DSL.or(conditions));
    }
}
