/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository.dao;

import org.febit.boot.auth.AuthSubject;
import org.jooq.Configuration;
import org.springframework.stereotype.Repository;

import org.febit.libci.platform.common.domain.ci.CiVariableScope;
import org.febit.libci.platform.common.jooq.BaseReadWriteDao;
import org.febit.libci.platform.jmodel.po.CiVariablePO;
import org.febit.libci.platform.jmodel.record.CiVariableRecord;
import org.febit.libci.platform.jmodel.table.TCiVariable;

import org.jspecify.annotations.Nullable;

import java.time.Instant;

@Repository
public class CiVariableDao extends BaseReadWriteDao<TCiVariable, CiVariablePO, Long, CiVariableRecord> {

    public CiVariableDao(Configuration conf) {
        super(conf);
    }

    @Nullable
    public CiVariablePO findBySystem(String key, String namespace) {
        return findBy(
                T.SCOPE.eq(CiVariableScope.SYSTEM),
                T.KEY.eq(key),
                T.NAMESPACE.eq(namespace),
                T.DELETED_AT.isNull()
        );
    }

    @Nullable
    public CiVariablePO findByProject(Long projectId, String key, String namespace) {
        return findBy(
                T.SCOPE.eq(CiVariableScope.PROJECT),
                T.PROJECT_ID.eq(projectId),
                T.KEY.eq(key),
                T.NAMESPACE.eq(namespace),
                T.DELETED_AT.isNull()
        );
    }

    @Nullable
    public CiVariablePO findByRepo(Long repoId, String key, String namespace) {
        return findBy(
                T.SCOPE.eq(CiVariableScope.GIT_REPO),
                T.GIT_REPO_ID.eq(repoId),
                T.KEY.eq(key),
                T.NAMESPACE.eq(namespace),
                T.DELETED_AT.isNull()
        );
    }

    public int deleteById(Long id, AuthSubject subject) {
        return dsl().update(T)
                .set(T.DELETED_BY, subject.identifier())
                .set(T.DELETED_AT, Instant.now())
                .where(
                        T.ID.eq(id),
                        T.DELETED_AT.isNull()
                )
                .execute();
    }
}
