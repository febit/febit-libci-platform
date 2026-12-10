/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository.dao;

import org.febit.boot.auth.AuthSubject;
import org.jooq.Condition;
import org.jooq.Configuration;
import org.jooq.impl.DSL;
import org.springframework.stereotype.Repository;

import org.febit.libci.platform.common.domain.runner.RunnerAccessLevel;
import org.febit.libci.platform.common.domain.runner.RunnerScope;
import org.febit.libci.platform.common.jooq.BaseReadWriteDao;
import org.febit.libci.platform.console.model.runner.RunnerMaintenanceCounts;
import org.febit.libci.platform.jmodel.po.RunnerPO;
import org.febit.libci.platform.jmodel.record.RunnerRecord;
import org.febit.libci.platform.jmodel.table.TRunner;

import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.Collection;
import java.util.List;

@Repository
public class RunnerDao extends BaseReadWriteDao<TRunner, RunnerPO, Long, RunnerRecord> {

    public RunnerDao(Configuration conf) {
        super(conf);
    }

    @Nullable
    @Override
    public RunnerPO findById(Long id) {
        return findBy(
                T.ID.eq(id),
                T.DEREGISTERED_AT.isNull()
        );
    }

    public List<RunnerPO> listByIds(Collection<Long> ids) {
        if (ids.isEmpty()) {
            return List.of();
        }
        return listBy(
                T.ID.in(ids),
                T.DEREGISTERED_AT.isNull()
        );
    }

    public List<RunnerPO> listActiveByProject(Long projectId) {
        return listBy(
                inScope(RunnerScope.PROJECT, projectId, null),
                T.DEREGISTERED_AT.isNull()
        );
    }

    public List<RunnerPO> listActiveByRepoIds(Collection<Long> repoIds) {
        if (repoIds.isEmpty()) {
            return List.of();
        }
        return listBy(
                T.SCOPE.eq(RunnerScope.GIT_REPO),
                T.GIT_REPO_ID.in(repoIds),
                T.DEREGISTERED_AT.isNull()
        );
    }

    public boolean existsInScope(
            RunnerScope scope, @Nullable Long projectId,
            @Nullable Long repoId, Long id
    ) {
        return existsBy(DSL.and(
                T.ID.eq(id),
                T.DEREGISTERED_AT.isNull(),
                inScope(scope, projectId, repoId)
        ));
    }

    private Condition inScope(
            RunnerScope scope, @Nullable Long projectId,
            @Nullable Long repoId
    ) {
        return switch (scope) {
            case SYSTEM -> T.SCOPE.eq(RunnerScope.SYSTEM);
            case PROJECT -> DSL.and(
                    T.SCOPE.eq(RunnerScope.PROJECT),
                    T.PROJECT_ID.eq(projectId)
            );
            case GIT_REPO -> DSL.and(
                    T.SCOPE.eq(RunnerScope.GIT_REPO),
                    T.GIT_REPO_ID.eq(repoId)
            );
        };
    }

    public RunnerMaintenanceCounts countByMaintenance() {
        var row = dsl().select(
                        DSL.count().filterWhere(T.DEREGISTERED_AT.isNull(), T.ENABLED.isTrue()),
                        DSL.count().filterWhere(T.DEREGISTERED_AT.isNull(), T.ENABLED.isFalse()),
                        DSL.count().filterWhere(T.DEREGISTERED_AT.isNull(), T.LOCKED.isTrue()),
                        DSL.count().filterWhere(T.DEREGISTERED_AT.isNotNull())
                )
                .from(T)
                .fetchOne();
        if (row == null) {
            return new RunnerMaintenanceCounts(0, 0, 0, 0);
        }
        return new RunnerMaintenanceCounts(
                row.value1(),
                row.value2(),
                row.value3(),
                row.value4()
        );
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
                        T.DEREGISTERED_AT.isNull()
                );
        return step.execute();
    }

    public int updatePolicy(
            Long id,
            @Nullable RunnerAccessLevel accessLevel,
            @Nullable Boolean runUntagged,
            @Nullable Integer timeoutMaxSec,
            AuthSubject auth
    ) {
        var now = Instant.now();
        var step = dsl().update(T)
                .set(T.UPDATED_AT, now);
        if (accessLevel != null) {
            step.set(T.ACCESS_LEVEL, accessLevel);
        }
        if (runUntagged != null) {
            step.set(T.RUN_UNTAGGED, runUntagged);
        }
        if (timeoutMaxSec != null) {
            step.set(T.TIMEOUT_MAX_SEC, timeoutMaxSec);
        }
        step.set(T.UPDATED_BY, auth.identifier())
                .where(
                        T.ID.eq(id),
                        T.DEREGISTERED_AT.isNull()
                );
        return step.execute();
    }

    public int updateTags(Long id, @Nullable List<String> tags, AuthSubject auth) {
        if (tags == null) {
            return 0;
        }
        var now = Instant.now();
        return dsl().update(T)
                .set(T.TAGS, tags)
                .set(T.UPDATED_AT, now)
                .set(T.UPDATED_BY, auth.identifier())
                .where(
                        T.ID.eq(id),
                        T.DEREGISTERED_AT.isNull()
                )
                .execute();
    }

    public int updateMaintenance(
            Long id,
            @Nullable Boolean enabled,
            @Nullable Boolean locked,
            @Nullable String maintenanceNote,
            AuthSubject auth
    ) {
        var now = Instant.now();
        var step = dsl().update(T)
                .set(T.UPDATED_AT, now);
        if (enabled != null) {
            step.set(T.ENABLED, enabled);
        }
        if (locked != null) {
            step.set(T.LOCKED, locked);
        }
        if (maintenanceNote != null) {
            step.set(T.MAINTENANCE_NOTE, maintenanceNote);
        }
        step.set(T.UPDATED_BY, auth.identifier())
                .where(
                        T.ID.eq(id),
                        T.DEREGISTERED_AT.isNull()
                );
        return step.execute();
    }

    private int deregister(AuthSubject subject, Condition... conditions) {
        var now = Instant.now();
        return dsl().update(T)
                .set(T.DEREGISTERED_AT, now)
                .set(T.DEREGISTERED_BY, subject.identifier())
                .set(T.UPDATED_AT, now)
                .set(T.UPDATED_BY, subject.identifier())
                .where(conditions)
                .execute();
    }

    public int deleteById(Long id, AuthSubject subject) {
        return deregister(
                subject,
                T.ID.eq(id),
                T.DEREGISTERED_AT.isNull()
        );
    }

    public int deregisterByProject(Long projectId, AuthSubject subject) {
        return deregister(
                subject,
                inScope(RunnerScope.PROJECT, projectId, null),
                T.DEREGISTERED_AT.isNull()
        );
    }

    public int deregisterByRepoIds(Collection<Long> repoIds, AuthSubject subject) {
        if (repoIds.isEmpty()) {
            return 0;
        }
        return deregister(
                subject,
                T.SCOPE.eq(RunnerScope.GIT_REPO),
                T.GIT_REPO_ID.in(repoIds),
                T.DEREGISTERED_AT.isNull()
        );
    }

}
