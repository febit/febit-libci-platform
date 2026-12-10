/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository;

import org.febit.lang.protocol.BusinessException;
import org.febit.lang.protocol.Pagination;
import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.activity.Activities;
import org.febit.libci.platform.common.domain.access.ProjectRole;
import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.common.domain.auth.AppAuthImpl;
import org.febit.libci.platform.common.domain.auth.SubjectKind;
import org.febit.libci.platform.console.auth.AuthingCache;
import org.febit.libci.platform.console.model.project.ProjectMemberFilter;
import org.febit.libci.platform.console.model.project.ProjectMemberPatchForm;
import org.febit.libci.platform.console.model.project.ProjectMemberUpdateForm;
import org.febit.libci.platform.console.repository.dao.AccountDao;
import org.febit.libci.platform.console.repository.dao.ProjectDao;
import org.febit.libci.platform.console.repository.dao.ProjectMemberDao;
import org.febit.libci.platform.console.support.ArchivedGuard;
import org.febit.libci.platform.jmodel.po.ProjectMemberPO;
import org.febit.libci.platform.test.db.RealPostgresTest;
import org.febit.libci.platform.test.db.SeedData;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@RealPostgresTest
class ProjectMemberRepoTest {

    private static final long PROJECT_ID = 1L;
    private static final AppAuth OPERATOR = AppAuthImpl.builder()
            .sid(900L)
            .kind(SubjectKind.USER)
            .identifier("user:900")
            .displayName("Tester")
            .build();

    private final ArchivedGuard guard = mock(ArchivedGuard.class);

    private ProjectMemberRepo repoOf(
            ProjectMemberDao memberDao, ProjectDao projectDao, AccountDao accountDao) {
        return new ProjectMemberRepo(OPERATOR, memberDao, projectDao, mock(Activities.class), accountDao,
                mock(AuthingCache.class), guard);
    }

    private static void seedAccounts(AccountDao dao, Long... accountIds) {
        for (var id : accountIds) {
            SeedData.insertOne(dao, """
                    {"id": %d, "username": "u%d", "displayName": "User %d"}
                    """.formatted(id, id, id));
        }
    }

    private static void seedMember(ProjectMemberDao dao, long accountId, ProjectRole... roles) {
        var values = Arrays.stream(roles)
                .map(role -> "\"" + role.name() + "\"")
                .collect(Collectors.joining(","));
        SeedData.insertOne(dao, """
                {"projectId": %d, "accountId": %d, "roles": [%s]}
                """.formatted(PROJECT_ID, accountId, values));
    }

    private static void seedProject(ProjectDao dao) {
        SeedData.insertOne(dao, """
                {"id": %d, "spaceId": 7, "rootSpaceId": 7, "name": "p", "path": "p", "fullPath": "g/p"}
                """.formatted(PROJECT_ID));
    }

    @Test
    void listReturnsTheMembersOfTheProject(ProjectMemberDao memberDao, ProjectDao projectDao,
            AccountDao accountDao) {
        seedAccounts(accountDao, 501L, 502L);
        seedMember(memberDao, 501L, ProjectRole.OWNER);
        seedMember(memberDao, 502L, ProjectRole.VIEWER);

        assertThat(repoOf(memberDao, projectDao, accountDao).list(PROJECT_ID)).hasSize(2)
                .allSatisfy(member -> assertThat(member).isInstanceOf(ProjectMemberPO.class));
    }

    @Test
    void searchScopesTheFormToTheProject(ProjectMemberDao memberDao, ProjectDao projectDao,
            AccountDao accountDao) {
        seedAccounts(accountDao, 501L, 502L);
        seedMember(memberDao, 501L, ProjectRole.OWNER);
        seedMember(memberDao, 502L, ProjectRole.VIEWER);
        var form = new ProjectMemberFilter();

        var page = repoOf(memberDao, projectDao, accountDao)
                .search(PROJECT_ID, Pagination.of(1, 20), form);

        assertThat(form.getProjectId()).isEqualTo(PROJECT_ID);
        assertThat(page.getRows()).hasSize(2)
                .allSatisfy(member -> assertThat(member).isInstanceOf(ProjectMemberPO.class));
    }

    @Test
    void setMembersAddsNewMembersAndSkipsTheUnchangedOnes(ProjectMemberDao memberDao, ProjectDao projectDao,
            AccountDao accountDao) {
        seedProject(projectDao);
        seedAccounts(accountDao, 501L, 502L);
        seedMember(memberDao, 502L, ProjectRole.VIEWER);
        var activities = mock(Activities.class);
        var repo = new ProjectMemberRepo(OPERATOR, memberDao, projectDao, activities, accountDao,
                mock(AuthingCache.class), guard);
        var form = new ProjectMemberPatchForm();
        form.setAccountIds(Set.of(501L, 502L));
        form.setRoles(Set.of(ProjectRole.VIEWER));

        repo.setMembers(PROJECT_ID, form);
        var members = repo.listByAccountIds(PROJECT_ID, form.getAccountIds());

        assertThat(members).hasSize(2);
        verify(activities, times(1)).publish(any());
    }

    @Test
    void setMembersRejectsDroppingTheLastOwner(ProjectMemberDao memberDao, ProjectDao projectDao,
            AccountDao accountDao) {
        seedProject(projectDao);
        seedAccounts(accountDao, 501L);
        seedMember(memberDao, 501L, ProjectRole.OWNER);
        var form = new ProjectMemberPatchForm();
        form.setAccountIds(Set.of(501L));
        form.setRoles(Set.of(ProjectRole.VIEWER));
        form.setExactly(true);

        assertThatThrownBy(() -> repoOf(memberDao, projectDao, accountDao).setMembers(PROJECT_ID, form))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void updateRejectsAnUnknownMember(ProjectMemberDao memberDao, ProjectDao projectDao, AccountDao accountDao) {
        seedAccounts(accountDao, 501L);
        var form = new ProjectMemberUpdateForm();
        form.setRoles(Set.of(ProjectRole.VIEWER));

        assertThatThrownBy(() -> repoOf(memberDao, projectDao, accountDao).update(PROJECT_ID, 501L, form))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void updateChangesTheRolesAndPublishesOnce(ProjectMemberDao memberDao, ProjectDao projectDao,
            AccountDao accountDao) {
        seedAccounts(accountDao, 501L);
        seedMember(memberDao, 501L, ProjectRole.VIEWER);
        var activities = mock(Activities.class);
        var repo = new ProjectMemberRepo(OPERATOR, memberDao, projectDao, activities, accountDao,
                mock(AuthingCache.class), guard);
        var form = new ProjectMemberUpdateForm();
        form.setRoles(Set.of(ProjectRole.DEVELOPER));
        form.setExactly(true);

        repo.update(PROJECT_ID, 501L, form);

        assertEquals(List.of(ProjectRole.DEVELOPER),
                memberDao.findByProjectAndAccount(PROJECT_ID, 501L).getRoles());
        verify(activities, times(1)).publish(any());
    }

    @Test
    void updateKeepsTheRolesAndPublishesNothingWhenNothingChanged(ProjectMemberDao memberDao,
            ProjectDao projectDao, AccountDao accountDao) {
        seedAccounts(accountDao, 501L);
        seedMember(memberDao, 501L, ProjectRole.VIEWER);
        var activities = mock(Activities.class);
        var repo = new ProjectMemberRepo(OPERATOR, memberDao, projectDao, activities, accountDao,
                mock(AuthingCache.class), guard);
        var form = new ProjectMemberUpdateForm();
        form.setRoles(Set.of(ProjectRole.VIEWER));

        repo.update(PROJECT_ID, 501L, form);

        verifyNoInteractions(activities);
    }

    @Test
    void removeRejectsTheLastOwner(ProjectMemberDao memberDao, ProjectDao projectDao, AccountDao accountDao) {
        seedAccounts(accountDao, 501L, 502L);
        seedMember(memberDao, 501L, ProjectRole.OWNER);
        seedMember(memberDao, 502L, ProjectRole.VIEWER);

        assertThatThrownBy(() -> repoOf(memberDao, projectDao, accountDao).remove(PROJECT_ID, 501L))
                .isInstanceOf(BusinessException.class);

        assertNotNull(memberDao.findByProjectAndAccount(PROJECT_ID, 501L));
    }

    @Test
    void removeAllowsWhenAnotherOwnerRemains(
            ProjectMemberDao memberDao, ProjectDao projectDao, AccountDao accountDao) {
        seedAccounts(accountDao, 501L, 502L);
        seedMember(memberDao, 501L, ProjectRole.OWNER);
        seedMember(memberDao, 502L, ProjectRole.OWNER);

        repoOf(memberDao, projectDao, accountDao).remove(PROJECT_ID, 501L);

        assertNull(memberDao.findByProjectAndAccount(PROJECT_ID, 501L));
        assertNotNull(memberDao.findByProjectAndAccount(PROJECT_ID, 502L));
    }

    @Test
    void removeAllowsNonOwnerRegardlessOfRoleCount(
            ProjectMemberDao memberDao, ProjectDao projectDao, AccountDao accountDao) {
        seedAccounts(accountDao, 501L, 502L);
        seedMember(memberDao, 501L, ProjectRole.OWNER);
        seedMember(memberDao, 502L, ProjectRole.DEVELOPER, ProjectRole.VIEWER);

        repoOf(memberDao, projectDao, accountDao).remove(PROJECT_ID, 502L);

        assertNull(memberDao.findByProjectAndAccount(PROJECT_ID, 502L));
    }

    @Test
    void removeRequiresAnExistingMember(
            ProjectMemberDao memberDao, ProjectDao projectDao, AccountDao accountDao) {
        seedAccounts(accountDao, 501L);
        seedMember(memberDao, 501L, ProjectRole.OWNER);

        assertThatThrownBy(() -> repoOf(memberDao, projectDao, accountDao).remove(PROJECT_ID, 999L))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void removeByIdsChecksTheWholeBatch(ProjectMemberDao memberDao, ProjectDao projectDao, AccountDao accountDao) {
        seedAccounts(accountDao, 501L, 502L);
        seedMember(memberDao, 501L, ProjectRole.OWNER);
        seedMember(memberDao, 502L, ProjectRole.OWNER);

        var repo = repoOf(memberDao, projectDao, accountDao);

        assertThatThrownBy(() -> repo.removeByIds(PROJECT_ID, List.of(501L, 502L)))
                .isInstanceOf(BusinessException.class);

        repo.removeByIds(PROJECT_ID, List.of(501L));
        assertNull(memberDao.findByProjectAndAccount(PROJECT_ID, 501L));
        assertEquals(1, memberDao.countByProjectAndRolesExcept(PROJECT_ID, List.of(ProjectRole.OWNER), List.of()));
    }

    @Test
    void initOwnersAddsEachAccountAsOwnerOnce(ProjectMemberDao memberDao, ProjectDao projectDao,
            AccountDao accountDao) {
        seedProject(projectDao);
        seedAccounts(accountDao, 501L, 502L);
        var activities = mock(Activities.class);
        var repo = new ProjectMemberRepo(OPERATOR, memberDao, projectDao, activities, accountDao,
                mock(AuthingCache.class), guard);

        repo.initOwners(PROJECT_ID, List.of(501L, 502L, 501L));

        assertThat(repo.list(PROJECT_ID)).hasSize(2)
                .allSatisfy(member -> assertThat(member.getRoles()).containsExactly(ProjectRole.OWNER));
        verify(activities, times(2)).publish(any());
    }

    @Test
    void deleteByProjectClearsMembersWithoutLastOwnerCheck(ProjectMemberDao memberDao, ProjectDao projectDao,
            AccountDao accountDao) {
        seedProject(projectDao);
        seedAccounts(accountDao, 501L, 502L);
        seedMember(memberDao, 501L, ProjectRole.OWNER);
        seedMember(memberDao, 502L, ProjectRole.OWNER);
        var activities = mock(Activities.class);
        var cache = mock(AuthingCache.class);
        var repo = new ProjectMemberRepo(OPERATOR, memberDao, projectDao, activities, accountDao,
                cache, guard);

        repo.deleteByProject(PROJECT_ID);

        assertThat(repo.list(PROJECT_ID)).isEmpty();
        verify(activities, times(2)).publish(any());
        verify(cache).evictProjectRole(PROJECT_ID, 501L);
        verify(cache).evictProjectRole(PROJECT_ID, 502L);
    }
}
