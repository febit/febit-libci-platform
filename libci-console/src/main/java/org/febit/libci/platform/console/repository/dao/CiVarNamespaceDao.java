/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository.dao;

import org.febit.boot.auth.AuthSubject;
import org.jooq.Configuration;
import org.jooq.impl.DSL;
import org.springframework.stereotype.Repository;

import org.febit.libci.platform.common.jooq.BaseReadWriteDao;
import org.febit.libci.platform.jmodel.po.CiVarNamespacePO;
import org.febit.libci.platform.jmodel.record.CiVarNamespaceRecord;
import org.febit.libci.platform.jmodel.table.TCiVarNamespace;

import org.jspecify.annotations.Nullable;

import java.time.Instant;

@Repository
public class CiVarNamespaceDao extends BaseReadWriteDao<TCiVarNamespace, CiVarNamespacePO, Long, CiVarNamespaceRecord> {

    public CiVarNamespaceDao(Configuration conf) {
        super(conf);
    }

    @Nullable
    public CiVarNamespacePO findByProjectAndName(Long projectId, String name) {
        return findBy(
                T.PROJECT_ID.eq(projectId),
                T.NAME.eq(name),
                T.DELETED_AT.isNull()
        );
    }

    public boolean existsByProjectAndName(Long projectId, String name, @Nullable Long excludeId) {
        var condition = DSL.and(
                T.PROJECT_ID.eq(projectId),
                T.NAME.eq(name),
                T.DELETED_AT.isNull()
        );
        if (excludeId != null) {
            condition = DSL.and(condition, T.ID.ne(excludeId));
        }
        return existsBy(condition);
    }

    public int updateBase(Long id, @Nullable String name, @Nullable String description, AuthSubject auth) {
        var now = Instant.now();
        var step = dsl().update(T)
                .set(T.UPDATED_AT, now);
        if (name != null) {
            step.set(T.NAME, name);
        }
        if (description != null) {
            step.set(T.DESCRIPTION, description);
        }
        step.set(T.UPDATED_BY, auth.identifier())
                .where(
                        T.ID.eq(id),
                        T.DELETED_AT.isNull()
                );
        return step.execute();
    }

    public int updatePolicy(
            Long id,
            @Nullable String tier,
            @Nullable Boolean isProtected,
            @Nullable Boolean requireApproval,
            @Nullable Instant autoStopAt,
            AuthSubject auth
    ) {
        var now = Instant.now();
        var step = dsl().update(T)
                .set(T.UPDATED_AT, now);
        if (tier != null) {
            step.set(T.TIER, tier);
        }
        if (isProtected != null) {
            step.set(T.PROTECTED, isProtected);
        }
        if (requireApproval != null) {
            step.set(T.REQUIRE_APPROVAL, requireApproval);
        }
        if (autoStopAt != null) {
            step.set(T.AUTO_STOP_AT, autoStopAt);
        }
        step.set(T.UPDATED_BY, auth.identifier())
                .where(
                        T.ID.eq(id),
                        T.DELETED_AT.isNull()
                );
        return step.execute();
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
