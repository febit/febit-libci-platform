/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.repository.dao;

import org.jooq.Configuration;
import org.springframework.stereotype.Repository;

import org.febit.libci.platform.common.jooq.BaseReadWriteDao;
import org.febit.libci.platform.jmodel.po.GitCommitPO;
import org.febit.libci.platform.jmodel.record.GitCommitRecord;
import org.febit.libci.platform.jmodel.table.TGitCommit;

@Repository
public class GitCommitDao extends BaseReadWriteDao<TGitCommit, GitCommitPO, Long, GitCommitRecord> {

    public GitCommitDao(Configuration conf) {
        super(conf);
    }

    public void insertIgnore(GitCommitPO po) {
        dsl().insertInto(T)
                .set(po.toRecord())
                .onConflict(T.REPO_ID, T.SHA)
                .doNothing()
                .execute();
    }
}
