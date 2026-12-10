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
import org.febit.libci.platform.jmodel.po.GitRepoStarPO;
import org.febit.libci.platform.jmodel.record.GitRepoStarRecord;
import org.febit.libci.platform.jmodel.table.TGitRepoStar;

import java.time.Instant;
import java.util.List;

@Repository
public class GitRepoStarDao extends BaseReadWriteDao<TGitRepoStar, GitRepoStarPO, Long, GitRepoStarRecord>
        implements IDeleteDao<TGitRepoStar, GitRepoStarPO, Long, GitRepoStarRecord> {

    public GitRepoStarDao(Configuration conf) {
        super(conf);
    }

    public List<Long> listGitRepoIdsByAccount(Long accountId) {
        return listFieldBy(
                T.REPO_ID,
                T.ACCOUNT_ID.eq(accountId)
        );
    }

    public void deleteByAccountAndRepo(Long accountId, Long repoId) {
        deleteBy(
                T.ACCOUNT_ID.eq(accountId),
                T.REPO_ID.eq(repoId)
        );
    }

    public void insertIfAbsent(Long accountId, Long repoId) {
        var now = Instant.now();
        dsl().insertInto(T,
                        T.ACCOUNT_ID,
                        T.REPO_ID,
                        T.CREATED_AT
                )
                .values(accountId, repoId, now)
                .onConflict(T.ACCOUNT_ID, T.REPO_ID)
                .doNothing()
                .execute();
    }
}
