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
import org.febit.libci.platform.console.model.ref.GitRefFilter;
import org.febit.libci.platform.jmodel.po.GitRefPO;
import org.febit.libci.platform.jmodel.record.GitRefRecord;
import org.febit.libci.platform.jmodel.table.TGitRef;

import java.util.List;

@Repository
public class GitRefDao extends BaseQueryDao<TGitRef, GitRefPO, Long, GitRefRecord> {

    public GitRefDao(Configuration conf) {
        super(conf);
    }

    public List<GitRefPO> listBy(GitRefFilter form, int limit) {
        var repoId = form.getRepoId();
        var cond = T.REPO_ID.eq(repoId);
        var kind = form.getKind();
        if (kind != null) {
            cond = DSL.and(cond, T.KIND.eq(kind));
        }
        var q = form.getQ();
        if (q != null && !q.isBlank()) {
            cond = DSL.and(cond, DSL.lower(T.NAME).contains(q.trim().toLowerCase()));
        }
        return dsl().selectFrom(T)
                .where(cond)
                .orderBy(T.KIND.asc(), T.NAME.asc())
                .limit(limit)
                .fetchInto(GitRefPO.class);
    }
}
