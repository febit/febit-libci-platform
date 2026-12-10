/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.webhook.repository.dao;

import org.jooq.Configuration;
import org.jooq.impl.DSL;
import org.springframework.stereotype.Repository;

import org.febit.libci.platform.common.jooq.BaseQueryDao;
import org.febit.libci.platform.jmodel.po.GitRepoPO;
import org.febit.libci.platform.jmodel.record.GitRepoRecord;
import org.febit.libci.platform.jmodel.table.TGitInstance;
import org.febit.libci.platform.jmodel.table.TGitRepo;
import org.febit.libci.platform.webhook.model.RepoBinding;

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

    @Nullable
    public RepoBinding findBindingById(Long id) {
        var instance = TGitInstance.GIT_INSTANCE;
        return dsl()
                .select(T.ID, T.PATH, instance.KIND)
                .from(T)
                .join(instance).on(instance.ID.eq(T.INSTANCE_ID))
                .where(DSL.and(
                        T.ID.eq(id),
                        T.DELETED_AT.isNull(),
                        instance.DELETED_AT.isNull()
                ))
                .fetchOne(r -> new RepoBinding(r.value1(), r.value2(), r.value3()));
    }

}
