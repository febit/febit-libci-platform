/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository.dao;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.auth.Auths;
import org.febit.libci.platform.common.domain.access.ProjectSpaceRole;
import org.febit.libci.platform.jmodel.po.ProjectSpaceMemberPO;
import org.febit.libci.platform.test.db.RealPostgresTest;
import org.febit.libci.platform.test.db.SeedData;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

@RealPostgresTest
class ProjectSpaceMemberDaoTest {

    private static List<ProjectSpaceMemberPO> seedMembers(ProjectSpaceMemberDao dao) {
        return SeedData.insertAll(dao, """
                [{"spaceId": 1, "accountId": 501, "role": "OWNER"},
                 {"spaceId": 1, "accountId": 502, "role": "USER"},
                 {"spaceId": 1, "accountId": 503, "role": "MAINTAINER"},
                 {"spaceId": 2, "accountId": 501, "role": "USER"}]
                """);
    }

    @Test
    void findBySpaceAndAccountResolvesRole(ProjectSpaceMemberDao dao) {
        var members = seedMembers(dao);

        var found = dao.findBySpaceAndAccount(1L, 502L);

        assertEquals(members.get(1).getId(), found.getId());
        assertEquals(ProjectSpaceRole.USER.getValue(), found.getRole());
        assertNull(dao.findBySpaceAndAccount(1L, 999L));
        assertNull(dao.findBySpaceAndAccount(999L, 501L));
    }

    @Test
    void listBySpaceReturnsEveryMemberOfThatSpace(ProjectSpaceMemberDao dao) {
        seedMembers(dao);

        assertThat(dao.listBySpace(1L))
                .extracting(ProjectSpaceMemberPO::getAccountId)
                .containsExactlyInAnyOrder(501L, 502L, 503L);
        assertThat(dao.listBySpace(999L)).isEmpty();
    }

    @Test
    void listBySpacesAndAccountPicksMembershipOfEachSpace(ProjectSpaceMemberDao dao) {
        seedMembers(dao);

        assertThat(dao.listBySpacesAndAccount(List.of(1L, 2L, 3L), 501L))
                .extracting(ProjectSpaceMemberPO::getSpaceId)
                .containsExactlyInAnyOrder(1L, 2L);
        assertThat(dao.listBySpacesAndAccount(List.of(), 501L)).isEmpty();
    }

    @Test
    void listBySpaceAndRolesMatchesListedRoleValues(ProjectSpaceMemberDao dao) {
        seedMembers(dao);

        assertThat(dao.listBySpaceAndRoles(1L, List.of(ProjectSpaceRole.OWNER, ProjectSpaceRole.MAINTAINER)))
                .extracting(ProjectSpaceMemberPO::getAccountId)
                .containsExactlyInAnyOrder(501L, 503L);
        assertThat(dao.listBySpaceAndRoles(1L, List.of(ProjectSpaceRole.USER)))
                .extracting(ProjectSpaceMemberPO::getAccountId)
                .containsExactly(502L);
        assertThat(dao.listBySpaceAndRoles(1L, List.of())).isEmpty();
        assertThat(dao.listBySpaceAndRoles(999L, List.of(ProjectSpaceRole.OWNER))).isEmpty();
    }

    @Test
    void listBySpaceAndAccountsFiltersByBothColumns(ProjectSpaceMemberDao dao) {
        seedMembers(dao);

        assertThat(dao.listBySpaceAndAccounts(1L, List.of(502L, 999L)))
                .extracting(ProjectSpaceMemberPO::getAccountId)
                .containsExactly(502L);
        assertThat(dao.listBySpaceAndAccounts(999L, List.of(501L))).isEmpty();
        assertThat(dao.listBySpaceAndAccounts(1L, List.of())).isEmpty();
    }

    @Test
    void lockAndListBySpaceAndAccountsReturnsTheRowsItLocks(ProjectSpaceMemberDao dao) {
        seedMembers(dao);

        assertThat(dao.lockAndListBySpaceAndAccounts(1L, List.of(501L, 503L)))
                .extracting(ProjectSpaceMemberPO::getAccountId)
                .containsExactlyInAnyOrder(501L, 503L);
        assertThat(dao.lockAndListBySpaceAndAccounts(1L, List.of())).isEmpty();
    }

    @Test
    void countBySpaceAndRolesExceptCountsOtherHolders(ProjectSpaceMemberDao dao) {
        seedMembers(dao);

                assertEquals(2, dao.countBySpaceAndRolesExcept(1L,
                List.of(ProjectSpaceRole.OWNER, ProjectSpaceRole.MAINTAINER), List.of()));
        assertEquals(0, dao.countBySpaceAndRolesExcept(1L, List.of(ProjectSpaceRole.OWNER), List.of(501L)));
        assertEquals(1, dao.countBySpaceAndRolesExcept(1L, List.of(ProjectSpaceRole.OWNER), List.of(999L)));
        assertEquals(0, dao.countBySpaceAndRolesExcept(1L, List.of(ProjectSpaceRole.USER), List.of(502L)));
        assertEquals(0, dao.countBySpaceAndRolesExcept(1L, List.of(), List.of()));
        assertEquals(0, dao.countBySpaceAndRolesExcept(999L, List.of(ProjectSpaceRole.OWNER), List.of()));
    }

    @Test
    void updateRolePersistsRoleAndAudit(ProjectSpaceMemberDao dao) {
        var member = seedMembers(dao).get(1);
        member.setRole(ProjectSpaceRole.OWNER.getValue());

        dao.updateRole(List.of(member), Auths.ADMIN);

        var after = dao.findById(member.getId());
        assertEquals(ProjectSpaceRole.OWNER.getValue(), after.getRole());
        assertEquals(Auths.ADMIN.identifier(), after.getUpdatedBy());
        assertNotNull(after.getUpdatedAt());
    }

    @Test
    void updateRoleOnEmptyInputIsNoop(ProjectSpaceMemberDao dao) {
        var member = seedMembers(dao).get(1);

        dao.updateRole(List.of(), Auths.ADMIN);

        assertEquals("", dao.findById(member.getId()).getUpdatedBy());
    }

    @Test
    void deleteBySpaceAndAccountRemovesOnlyThatMembership(ProjectSpaceMemberDao dao) {
        seedMembers(dao);

        assertEquals(1, dao.deleteBySpaceAndAccount(1L, 502L));

        assertThat(dao.listBySpace(1L))
                .extracting(ProjectSpaceMemberPO::getAccountId)
                .containsExactlyInAnyOrder(501L, 503L);
        assertThat(dao.listBySpace(2L)).hasSize(1);
    }

    @Test
    void deleteBySpaceAndAccountsRemovesTheListedMemberships(ProjectSpaceMemberDao dao) {
        seedMembers(dao);

        assertEquals(2, dao.deleteBySpaceAndAccounts(1L, List.of(502L, 503L, 999L)));

        assertThat(dao.listBySpace(1L))
                .extracting(ProjectSpaceMemberPO::getAccountId)
                .containsExactly(501L);
    }

    @Test
    void deleteBySpaceAndAccountsOnEmptyInputIsNoop(ProjectSpaceMemberDao dao) {
        seedMembers(dao);

        assertThat(dao.deleteBySpaceAndAccounts(1L, List.of())).isZero();

        assertThat(dao.listBySpace(1L)).hasSize(3);
    }
}
