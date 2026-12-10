/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository.dao;

import org.febit.boot.auth.AuthSubject;
import org.febit.common.jooq.IDeleteDao;
import org.jooq.Configuration;
import org.jooq.impl.DSL;
import org.springframework.stereotype.Repository;

import org.febit.libci.platform.common.domain.access.ProjectRole;
import org.febit.libci.platform.common.jooq.BaseReadWriteDao;
import org.febit.libci.platform.jmodel.po.ProjectMemberPO;
import org.febit.libci.platform.jmodel.record.ProjectMemberRecord;
import org.febit.libci.platform.jmodel.table.TProjectMember;

import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.Collection;
import java.util.List;

@Repository
public class ProjectMemberDao
        extends BaseReadWriteDao<TProjectMember, ProjectMemberPO, Long, ProjectMemberRecord>
        implements IDeleteDao<TProjectMember, ProjectMemberPO, Long, ProjectMemberRecord> {

    public ProjectMemberDao(Configuration conf) {
        super(conf);
    }

    @Nullable
    public ProjectMemberPO findByProjectAndAccount(Long projectId, Long accountId) {
        return findBy(
                T.PROJECT_ID.eq(projectId),
                T.ACCOUNT_ID.eq(accountId)
        );
    }

    public List<ProjectMemberPO> listByProjectsAndAccount(Collection<Long> projectIds, Long accountId) {
        if (projectIds.isEmpty()) {
            return List.of();
        }
        return listBy(
                T.PROJECT_ID.in(projectIds),
                T.ACCOUNT_ID.eq(accountId)
        );
    }

    public List<ProjectMemberPO> listByProject(Long projectId) {
        return listBy(T.PROJECT_ID.eq(projectId));
    }

    public List<ProjectMemberPO> listByProjectAndAccounts(Long projectId, Collection<Long> accountIds) {
        if (accountIds.isEmpty()) {
            return List.of();
        }
        return listBy(
                T.PROJECT_ID.eq(projectId),
                T.ACCOUNT_ID.in(accountIds)
        );
    }

    public long countByProjectAndRolesExcept(
            Long projectId, List<ProjectRole> roles, Collection<Long> exceptAccountIds
    ) {
        if (roles.isEmpty()) {
            return 0;
        }
        // The bound value must declare ROLES' type, or jOOQ infers it from the List implementation and rejects the dialect.
        var condition = DSL.and(
                T.PROJECT_ID.eq(projectId),
                DSL.or(roles.stream()
                        .map(role -> DSL.condition(
                                "{0} @> {1}::jsonb",
                                T.ROLES,
                                DSL.val(List.of(role), T.ROLES)
                        ))
                        .toList()
                )
        );
        if (!exceptAccountIds.isEmpty()) {
            condition = DSL.and(condition, T.ACCOUNT_ID.notIn(exceptAccountIds));
        }
        return countBy(condition);
    }

    public void updateRoles(Collection<ProjectMemberPO> members, AuthSubject auth) {
        if (members.isEmpty()) {
            return;
        }
        var now = Instant.now();
        var by = auth.identifier();
        for (var member : members) {
            dsl().update(T)
                    .set(T.ROLES, member.getRoles())
                    .set(T.UPDATED_AT, now)
                    .set(T.UPDATED_BY, by)
                    .where(T.ID.eq(member.getId()))
                    .execute();
        }
    }

    public void upsertRoles(Long projectId, Long accountId, Collection<ProjectRole> roles, AuthSubject auth) {
        var now = Instant.now();
        var by = auth.identifier();
        var roleList = roles.stream().distinct().toList();
        insert().columns(
                        T.PROJECT_ID,
                        T.ACCOUNT_ID,
                        T.ROLES,
                        T.CREATED_AT,
                        T.CREATED_BY,
                        T.UPDATED_AT,
                        T.UPDATED_BY
                )
                .values(
                        DSL.val(projectId),
                        DSL.val(accountId),
                        DSL.val(roleList, T.ROLES),
                        DSL.val(now),
                        DSL.val(by),
                        DSL.val(now),
                        DSL.val(by)
                )
                .onConflict(T.PROJECT_ID, T.ACCOUNT_ID)
                .doUpdate()
                .set(T.ROLES, DSL.excluded(T.ROLES))
                .set(T.UPDATED_AT, DSL.val(now))
                .set(T.UPDATED_BY, DSL.val(by))
                .execute();
    }

    public List<ProjectMemberPO> lockAndListByProjectAndAccounts(
            Long projectId, Collection<Long> accountIds
    ) {
        if (accountIds.isEmpty()) {
            return List.of();
        }
        return dsl().selectFrom(T)
                .where(DSL.and(
                        T.PROJECT_ID.eq(projectId),
                        T.ACCOUNT_ID.in(accountIds)
                ))
                .forUpdate()
                .fetchInto(ProjectMemberPO.class);
    }

    @Nullable
    public ProjectMemberPO lockAndFind(Long projectId, Long accountId) {
        var rows = lockAndListByProjectAndAccounts(projectId, List.of(accountId));
        return rows.isEmpty() ? null : rows.getFirst();
    }

    public int deleteByProjectAndAccount(Long projectId, Long accountId) {
        return deleteBy(
                T.PROJECT_ID.eq(projectId),
                T.ACCOUNT_ID.eq(accountId)
        );
    }

    public int deleteByProjectAndAccounts(Long projectId, Collection<Long> accountIds) {
        if (accountIds.isEmpty()) {
            return 0;
        }
        return deleteBy(
                T.PROJECT_ID.eq(projectId),
                T.ACCOUNT_ID.in(accountIds)
        );
    }

    public int deleteByProject(Long projectId) {
        return deleteBy(
                T.PROJECT_ID.eq(projectId)
        );
    }

    public List<Long> deleteByProjectReturningAccountIds(Long projectId) {
        return dsl().deleteFrom(T)
                .where(T.PROJECT_ID.eq(projectId))
                .returning(T.ACCOUNT_ID)
                .fetch(T.ACCOUNT_ID);
    }
}
