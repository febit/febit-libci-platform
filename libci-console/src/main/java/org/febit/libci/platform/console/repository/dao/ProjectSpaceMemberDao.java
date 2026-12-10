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

import org.febit.libci.platform.common.domain.access.ProjectSpaceRole;
import org.febit.libci.platform.common.jooq.BaseReadWriteDao;
import org.febit.libci.platform.jmodel.po.ProjectSpaceMemberPO;
import org.febit.libci.platform.jmodel.record.ProjectSpaceMemberRecord;
import org.febit.libci.platform.jmodel.table.TProjectSpaceMember;

import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.Collection;
import java.util.List;

@Repository
public class ProjectSpaceMemberDao
        extends BaseReadWriteDao<TProjectSpaceMember, ProjectSpaceMemberPO, Long, ProjectSpaceMemberRecord> {

    public ProjectSpaceMemberDao(Configuration conf) {
        super(conf);
    }

    @Nullable
    public ProjectSpaceMemberPO findBySpaceAndAccount(Long spaceId, Long accountId) {
        return findBy(
                T.SPACE_ID.eq(spaceId),
                T.ACCOUNT_ID.eq(accountId)
        );
    }

    public List<ProjectSpaceMemberPO> listBySpace(Long spaceId) {
        return listBy(T.SPACE_ID.eq(spaceId));
    }

    public List<ProjectSpaceMemberPO> listBySpacesAndAccount(Collection<Long> spaceIds, Long accountId) {
        if (spaceIds.isEmpty()) {
            return List.of();
        }
        return listBy(
                T.SPACE_ID.in(spaceIds),
                T.ACCOUNT_ID.eq(accountId)
        );
    }

    public List<ProjectSpaceMemberPO> listBySpaceAndRoles(
            Long spaceId, Collection<ProjectSpaceRole> roles
    ) {
        if (roles.isEmpty()) {
            return List.of();
        }
        var roleValues = roles.stream()
                .map(ProjectSpaceRole::getValue)
                .toList();
        return listBy(
                T.SPACE_ID.eq(spaceId),
                T.ROLE.in(roleValues)
        );
    }

    public List<ProjectSpaceMemberPO> listBySpaceAndAccounts(
            Long spaceId, Collection<Long> accountIds
    ) {
        if (accountIds.isEmpty()) {
            return List.of();
        }
        return listBy(
                T.SPACE_ID.eq(spaceId),
                T.ACCOUNT_ID.in(accountIds)
        );
    }

    /**
     * {@code SELECT ... FOR UPDATE}: the last-owner check relies on this row lock, so it must stay in the query.
     */
    public List<ProjectSpaceMemberPO> lockAndListBySpaceAndAccounts(
            Long spaceId, Collection<Long> accountIds
    ) {
        if (accountIds.isEmpty()) {
            return List.of();
        }
        return dsl().selectFrom(T)
                .where(DSL.and(
                        T.SPACE_ID.eq(spaceId),
                        T.ACCOUNT_ID.in(accountIds)
                ))
                .forUpdate()
                .fetchInto(ProjectSpaceMemberPO.class);
    }

    public long countBySpaceAndRolesExcept(
            Long spaceId, Collection<ProjectSpaceRole> roles, Collection<Long> exceptAccountIds
    ) {
        if (roles.isEmpty()) {
            return 0;
        }
        var roleValues = roles.stream()
                .map(ProjectSpaceRole::getValue)
                .toList();
        var condition = DSL.and(
                T.SPACE_ID.eq(spaceId),
                T.ROLE.in(roleValues)
        );
        if (!exceptAccountIds.isEmpty()) {
            condition = DSL.and(condition, T.ACCOUNT_ID.notIn(exceptAccountIds));
        }
        return countBy(condition);
    }

    public void updateRole(Collection<ProjectSpaceMemberPO> members, AuthSubject auth) {
        if (members.isEmpty()) {
            return;
        }
        var now = Instant.now();
        var by = auth.identifier();
        for (var member : members) {
            dsl().update(T)
                    .set(T.ROLE, member.getRole())
                    .set(T.UPDATED_AT, now)
                    .set(T.UPDATED_BY, by)
                    .where(T.ID.eq(member.getId()))
                    .execute();
        }
    }

    public int deleteBySpaceAndAccount(Long spaceId, Long accountId) {
        return dsl().deleteFrom(T)
                .where(DSL.and(
                        T.SPACE_ID.eq(spaceId),
                        T.ACCOUNT_ID.eq(accountId)
                ))
                .execute();
    }

    public int deleteBySpaceAndAccounts(Long spaceId, Collection<Long> accountIds) {
        if (accountIds.isEmpty()) {
            return 0;
        }
        return dsl().deleteFrom(T)
                .where(DSL.and(
                        T.SPACE_ID.eq(spaceId),
                        T.ACCOUNT_ID.in(accountIds)
                ))
                .execute();
    }
}
