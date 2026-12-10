/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository.dao;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.auth.Auths;
import org.febit.libci.platform.common.domain.access.ProjectRole;
import org.febit.libci.platform.jmodel.po.ProjectMemberPO;
import org.febit.libci.platform.test.db.RealPostgresTest;
import org.febit.libci.platform.test.db.SeedData;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

@RealPostgresTest
class ProjectMemberDaoTest {

    private static List<ProjectMemberPO> seedMembers(ProjectMemberDao dao) {
        return SeedData.insertAll(dao, """
                [{"projectId": 1, "accountId": 501, "roles": ["OWNER"]},
                 {"projectId": 1, "accountId": 502, "roles": ["DEVELOPER", "VIEWER"]},
                 {"projectId": 1, "accountId": 503, "roles": ["VIEWER"]},
                 {"projectId": 2, "accountId": 501, "roles": ["VIEWER"]}]
                """);
    }

    @Test
    void findByProjectAndAccountResolvesRoles(ProjectMemberDao dao) {
        var members = seedMembers(dao);

        var found = dao.findByProjectAndAccount(1L, 502L);

        assertEquals(members.get(1).getId(), found.getId());
        assertThat(found.getRoles()).containsExactly(ProjectRole.DEVELOPER, ProjectRole.VIEWER);
        assertNull(dao.findByProjectAndAccount(1L, 999L));
        assertNull(dao.findByProjectAndAccount(999L, 501L));
    }

    @Test
    void listByProjectsAndAccountPicksMembershipOfEachProject(ProjectMemberDao dao) {
        seedMembers(dao);

        assertThat(dao.listByProjectsAndAccount(List.of(1L, 2L, 3L), 501L))
                .extracting(ProjectMemberPO::getProjectId)
                .containsExactlyInAnyOrder(1L, 2L);
        assertThat(dao.listByProjectsAndAccount(List.of(), 501L)).isEmpty();
    }

    @Test
    void listByProjectAndAccountsFiltersByBothColumns(ProjectMemberDao dao) {
        seedMembers(dao);

        assertThat(dao.listByProjectAndAccounts(1L, List.of(501L, 502L)))
                .extracting(ProjectMemberPO::getAccountId)
                .containsExactlyInAnyOrder(501L, 502L);
        assertThat(dao.listByProjectAndAccounts(1L, List.of(502L, 999L)))
                .extracting(ProjectMemberPO::getAccountId)
                .containsExactly(502L);
        assertThat(dao.listByProjectAndAccounts(999L, List.of(501L))).isEmpty();
        assertThat(dao.listByProjectAndAccounts(1L, List.of())).isEmpty();
    }

    @Test
    void listByProjectReturnsEveryMemberOfThatProject(ProjectMemberDao dao) {
        seedMembers(dao);

        assertThat(dao.listByProject(1L))
                .extracting(ProjectMemberPO::getAccountId)
                .containsExactlyInAnyOrder(501L, 502L, 503L);
        assertThat(dao.listByProject(999L)).isEmpty();
    }

    @Test
    void countByProjectAndRolesExceptCountsOtherHolders(ProjectMemberDao dao) {
        seedMembers(dao);

        assertEquals(2, dao.countByProjectAndRolesExcept(1L, List.of(ProjectRole.VIEWER), List.of()));
        assertEquals(0, dao.countByProjectAndRolesExcept(1L, List.of(ProjectRole.MAINTAINER), List.of()));
        assertEquals(1, dao.countByProjectAndRolesExcept(1L, List.of(ProjectRole.VIEWER), List.of(502L)));
        assertEquals(0, dao.countByProjectAndRolesExcept(1L, List.of(ProjectRole.OWNER), List.of(501L)));
        assertEquals(1, dao.countByProjectAndRolesExcept(1L, List.of(ProjectRole.OWNER), List.of(999L)));
        assertEquals(0, dao.countByProjectAndRolesExcept(1L, List.of(), List.of()));
        assertEquals(0, dao.countByProjectAndRolesExcept(999L, List.of(ProjectRole.VIEWER), List.of()));
    }

    @Test
    void countByProjectAndRolesExceptMatchesAnyListedRole(ProjectMemberDao dao) {
        seedMembers(dao);

        assertEquals(3, dao.countByProjectAndRolesExcept(1L,
                List.of(ProjectRole.OWNER, ProjectRole.DEVELOPER, ProjectRole.VIEWER), List.of()));
        assertEquals(2, dao.countByProjectAndRolesExcept(1L,
                List.of(ProjectRole.OWNER, ProjectRole.DEVELOPER), List.of()));
        assertEquals(2, dao.countByProjectAndRolesExcept(1L,
                List.of(ProjectRole.DEVELOPER, ProjectRole.VIEWER), List.of()));
        assertEquals(1, dao.countByProjectAndRolesExcept(1L,
                List.of(ProjectRole.OWNER, ProjectRole.DEVELOPER), List.of(501L)));
    }

    @Test
    void updateRolesPersistsRolesAndAudit(ProjectMemberDao dao) {
        var member = seedMembers(dao).get(1);
        member.setRoles(List.of(ProjectRole.MAINTAINER));

        dao.updateRoles(List.of(member), Auths.ADMIN);

        var after = dao.findById(member.getId());
        assertThat(after.getRoles()).containsExactly(ProjectRole.MAINTAINER);
        assertEquals(Auths.ADMIN.identifier(), after.getUpdatedBy());
        assertNotNull(after.getUpdatedAt());
    }

    @Test
    void updateRolesOnEmptyInputIsNoop(ProjectMemberDao dao) {
        var member = seedMembers(dao).get(1);

        dao.updateRoles(List.of(), Auths.ADMIN);

        assertEquals("", dao.findById(member.getId()).getUpdatedBy());
    }

    @Test
    void upsertRolesInsertsThenUpdatesTheSameRow(ProjectMemberDao dao) {
        dao.upsertRoles(1L, 501L, List.of(ProjectRole.VIEWER, ProjectRole.VIEWER), Auths.ADMIN);

        var created = dao.findByProjectAndAccount(1L, 501L);
        assertThat(created.getRoles()).containsExactly(ProjectRole.VIEWER);
        assertEquals(Auths.ADMIN.identifier(), created.getCreatedBy());

        dao.upsertRoles(1L, 501L, List.of(ProjectRole.OWNER), Auths.SYSTEM);

        var updated = dao.findByProjectAndAccount(1L, 501L);
        assertEquals(created.getId(), updated.getId());
        assertThat(updated.getRoles()).containsExactly(ProjectRole.OWNER);
        assertEquals(Auths.ADMIN.identifier(), updated.getCreatedBy());
        assertEquals(Auths.SYSTEM.identifier(), updated.getUpdatedBy());
    }

    @Test
    void lockAndFindReturnsTheRowItLocks(ProjectMemberDao dao) {
        var members = seedMembers(dao);

        var locked = dao.lockAndFind(1L, 502L);

        assertEquals(members.get(1).getId(), locked.getId());
        assertThat(dao.lockAndListByProjectAndAccounts(1L, List.of(501L, 502L))).hasSize(2);
        assertThat(dao.lockAndListByProjectAndAccounts(1L, List.of())).isEmpty();
        assertNull(dao.lockAndFind(1L, 999L));
    }

    @Test
    void deleteByProjectAndAccountRemovesOnlyThatMembership(ProjectMemberDao dao) {
        seedMembers(dao);

        assertEquals(1, dao.deleteByProjectAndAccount(1L, 502L));

        assertThat(dao.listByProject(1L))
                .extracting(ProjectMemberPO::getAccountId)
                .containsExactlyInAnyOrder(501L, 503L);
        assertThat(dao.listByProject(2L)).hasSize(1);
    }

    @Test
    void deleteByProjectAndAccountsRemovesTheListedMemberships(ProjectMemberDao dao) {
        seedMembers(dao);

        assertEquals(2, dao.deleteByProjectAndAccounts(1L, List.of(502L, 503L, 999L)));

        assertThat(dao.listByProject(1L))
                .extracting(ProjectMemberPO::getAccountId)
                .containsExactly(501L);
    }

    @Test
    void deleteByProjectAndAccountsOnEmptyInputIsNoop(ProjectMemberDao dao) {
        seedMembers(dao);

        assertThat(dao.deleteByProjectAndAccounts(1L, List.of())).isZero();

        assertThat(dao.listByProject(1L)).hasSize(3);
    }

    @Test
    void deleteByProjectRemovesEveryMembershipOfThatProject(ProjectMemberDao dao) {
        seedMembers(dao);

        assertEquals(3, dao.deleteByProject(1L));

        assertThat(dao.listByProject(1L)).isEmpty();
        assertThat(dao.listByProject(2L)).hasSize(1);
    }
}
