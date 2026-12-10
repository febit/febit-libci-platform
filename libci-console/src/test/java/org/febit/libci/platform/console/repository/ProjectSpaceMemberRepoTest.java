/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository;

import org.febit.lang.protocol.Page;
import org.febit.lang.protocol.Pagination;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.annotation.Transactional;

import org.febit.libci.platform.common.audit.Audits;
import org.febit.libci.platform.common.domain.access.ProjectSpaceRole;
import org.febit.libci.platform.common.domain.audit.SysAuditEvent;
import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.console.auth.AuthingCache;
import org.febit.libci.platform.console.model.audit.data.MemberAddedData;
import org.febit.libci.platform.console.model.audit.data.MemberRemovedData;
import org.febit.libci.platform.console.model.audit.data.MemberRoleChangedData;
import org.febit.libci.platform.console.model.project.ProjectMemberPatchForm;
import org.febit.libci.platform.console.model.projectspace.ProjectSpaceMemberFilter;
import org.febit.libci.platform.console.model.projectspace.ProjectSpaceMemberPatchForm;
import org.febit.libci.platform.console.model.projectspace.ProjectSpaceMemberUpdateForm;
import org.febit.libci.platform.console.repository.dao.AccountDao;
import org.febit.libci.platform.console.repository.dao.ProjectSpaceDao;
import org.febit.libci.platform.console.repository.dao.ProjectSpaceMemberDao;
import org.febit.libci.platform.jmodel.po.ProjectSpaceMemberPO;

import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProjectSpaceMemberRepoTest {

    private static final long SPACE_ID = 11L;
    private static final long ACCOUNT_ID = 9L;
    private static final String SPACE_NAME = "Platform";
    private static final String OPERATOR = "tester";

    @Mock
    private AppAuth auth;
    @Mock
    private ProjectSpaceDao dao;
    @Mock
    private ProjectSpaceMemberDao memberDao;
    @Mock
    private AccountDao accountDao;
    @Mock
    private Audits audits;
    @Mock
    private AuthingCache authingCache;

    @InjectMocks
    private ProjectSpaceMemberRepo repo;

    private static ProjectSpaceMemberPO member(String role) {
        var po = new ProjectSpaceMemberPO();
        po.setSpaceId(SPACE_ID);
        po.setAccountId(ACCOUNT_ID);
        po.setRole(role);
        return po;
    }

    private static ProjectSpaceMemberPatchForm patch(ProjectSpaceRole role, @Nullable Boolean exactly) {
        var form = new ProjectSpaceMemberPatchForm();
        form.setAccountIds(Set.of(ACCOUNT_ID));
        form.setRole(role);
        form.setExactly(exactly);
        return form;
    }

    private void givenSpaceName() {
        when(dao.findNameById(SPACE_ID)).thenReturn(SPACE_NAME);
    }

    private void givenAccountName() {
        when(accountDao.findDisplayNamesOrIds(any())).thenReturn(Map.of(ACCOUNT_ID, "Bob"));
    }

    private SysAuditEvent capturedAudit() {
        var captor = ArgumentCaptor.forClass(SysAuditEvent.Builder.class);
        verify(audits).publish(captor.capture());
        return captor.getValue().build();
    }

    @Test
    void listReturnsMemberPos() {
        when(memberDao.listBySpace(SPACE_ID)).thenReturn(List.of(member(ProjectSpaceRole.USER.getValue())));

        assertThat(repo.list(SPACE_ID)).hasSize(1)
                .allSatisfy(po -> assertThat(po).isInstanceOf(ProjectSpaceMemberPO.class));
    }

    @Test
    void listAdminsReturnsMemberPos() {
        when(memberDao.listBySpaceAndRoles(SPACE_ID, ProjectSpaceRole.ADMIN_ROLES))
                .thenReturn(List.of(member(ProjectSpaceRole.OWNER.getValue())));

        assertThat(repo.listAdmins(SPACE_ID)).hasSize(1)
                .allSatisfy(po -> assertThat(po).isInstanceOf(ProjectSpaceMemberPO.class));
    }

    @Test
    void searchReturnsMemberPosAndScopesTheForm() {
        var form = new ProjectSpaceMemberFilter();
        var page = Pagination.of(1, 20);
        when(memberDao.page(page, form)).thenReturn(Page.of(1, 20, 1,
                List.of(member(ProjectSpaceRole.USER.getValue()))));

        var result = repo.search(SPACE_ID, page, form);

        assertThat(form.getSpaceId()).isEqualTo(SPACE_ID);
        assertThat(result.getRows()).hasSize(1)
                .allSatisfy(po -> assertThat(po).isInstanceOf(ProjectSpaceMemberPO.class));
    }

    @Test
    void add_insertsNewMemberAndRecordsAudit() {
        givenSpaceName();
        givenAccountName();
        when(auth.identifier()).thenReturn(OPERATOR);
        when(memberDao.lockAndListBySpaceAndAccounts(eq(SPACE_ID), any())).thenReturn(List.of());

        repo.add(SPACE_ID, patch(ProjectSpaceRole.USER, false));

        var inserted = ArgumentCaptor.<List<ProjectSpaceMemberPO>>captor();
        verify(memberDao).insert(inserted.capture());
        assertThat(inserted.getValue()).hasSize(1);
        var po = inserted.getValue().getFirst();
        assertEquals(ProjectSpaceRole.USER.getValue(), po.getRole());
        assertEquals(SPACE_ID, po.getSpaceId());
        assertEquals(ACCOUNT_ID, po.getAccountId());
        assertEquals(OPERATOR, po.getCreatedBy());

        var audit = capturedAudit();
        var data = assertInstanceOf(MemberAddedData.class, audit.data());
        assertEquals("Bob", audit.objectLabel());
        assertEquals(ProjectSpaceRole.USER, data.role());
        verify(memberDao).updateRole(eq(List.of()), any());
    }

    @Test
    void add_upgradesRoleWhenRequestedHigherWithoutExactly() {
        givenSpaceName();
        givenAccountName();
        when(auth.identifier()).thenReturn(OPERATOR);
        when(memberDao.lockAndListBySpaceAndAccounts(eq(SPACE_ID), any()))
                .thenReturn(List.of(member(ProjectSpaceRole.USER.getValue())));

        repo.add(SPACE_ID, patch(ProjectSpaceRole.MAINTAINER, false));

        var updated = ArgumentCaptor.<List<ProjectSpaceMemberPO>>captor();
        verify(memberDao).updateRole(updated.capture(), any());
        var po = updated.getValue().getFirst();
        assertEquals(ProjectSpaceRole.MAINTAINER.getValue(), po.getRole());

        var data = assertInstanceOf(MemberRoleChangedData.class, capturedAudit().data());
        assertEquals(ProjectSpaceRole.USER, data.roleFrom());
        assertEquals(ProjectSpaceRole.MAINTAINER, data.roleTo());
        var inserted = ArgumentCaptor.<List<ProjectSpaceMemberPO>>captor();
        verify(memberDao).insert(inserted.capture());
        assertThat(inserted.getValue()).isEmpty();
    }

    @Test
    void add_skipsUnchangedRole() {
        givenSpaceName();
        givenAccountName();
        when(memberDao.lockAndListBySpaceAndAccounts(eq(SPACE_ID), any()))
                .thenReturn(List.of(member(ProjectSpaceRole.USER.getValue())));

        repo.add(SPACE_ID, patch(ProjectSpaceRole.USER, false));

        verifyNoInteractions(audits);
        var inserted = ArgumentCaptor.<List<ProjectSpaceMemberPO>>captor();
        verify(memberDao).insert(inserted.capture());
        assertThat(inserted.getValue()).isEmpty();
        verify(memberDao).updateRole(eq(List.of()), any());
    }

    @Test
    void add_rejectsDemotingLastOwner() {
        givenSpaceName();
        givenAccountName();
        when(auth.identifier()).thenReturn(OPERATOR);
        when(memberDao.lockAndListBySpaceAndAccounts(eq(SPACE_ID), any()))
                .thenReturn(List.of(member(ProjectSpaceRole.OWNER.getValue())));
        when(memberDao.countBySpaceAndRolesExcept(
                eq(SPACE_ID), eq(Set.of(ProjectSpaceRole.OWNER)), anyCollection()))
                .thenReturn(0L);

        var ex = assertThrows(RuntimeException.class,
                () -> repo.add(SPACE_ID, patch(ProjectSpaceRole.USER, true)));

        assertThat(ex).hasMessageContaining("last owner");
        verifyNoInteractions(audits);
        verify(memberDao, never()).insert(anyList());
        verify(memberDao, never()).updateRole(anyList(), any());
    }

    @Test
    void add_keepsOwnerWhenOnlyOwnerStaysOwner() {
        givenSpaceName();
        givenAccountName();
        when(auth.identifier()).thenReturn(OPERATOR);
        when(memberDao.lockAndListBySpaceAndAccounts(eq(SPACE_ID), any()))
                .thenReturn(List.of(member(ProjectSpaceRole.OWNER.getValue())));

        repo.add(SPACE_ID, patch(ProjectSpaceRole.OWNER, true));

        verifyNoInteractions(audits);
        verify(memberDao, never()).countBySpaceAndRolesExcept(any(), any(), any());
    }

    @Test
    void update_recordsRoleChange() {
        givenSpaceName();
        when(accountDao.findDisplayNameOrId(ACCOUNT_ID)).thenReturn("Bob");
        when(memberDao.lockAndListBySpaceAndAccounts(SPACE_ID, List.of(ACCOUNT_ID)))
                .thenReturn(List.of(member(ProjectSpaceRole.USER.getValue())));

        var form = new ProjectSpaceMemberUpdateForm();
        form.setRole(ProjectSpaceRole.MAINTAINER);
        form.setExactly(false);
        repo.update(SPACE_ID, ACCOUNT_ID, form);

        verify(memberDao).updateRole(anyList(), any());
        var data = assertInstanceOf(MemberRoleChangedData.class, capturedAudit().data());
        assertEquals(ProjectSpaceRole.MAINTAINER, data.roleTo());
    }

    @Test
    void update_demotingLastOwnerIsRejected() {
        givenSpaceName();
        when(memberDao.lockAndListBySpaceAndAccounts(SPACE_ID, List.of(ACCOUNT_ID)))
                .thenReturn(List.of(member(ProjectSpaceRole.OWNER.getValue())));
        when(memberDao.countBySpaceAndRolesExcept(
                eq(SPACE_ID), eq(Set.of(ProjectSpaceRole.OWNER)), anyCollection()))
                .thenReturn(0L);

        var form = new ProjectSpaceMemberUpdateForm();
        form.setRole(ProjectSpaceRole.USER);
        form.setExactly(true);

        assertThrows(RuntimeException.class, () -> repo.update(SPACE_ID, ACCOUNT_ID, form));

        verify(memberDao, never()).updateRole(anyList(), any());
        verifyNoInteractions(audits);
    }

    @Test
    void remove_publishesAuditAndDeletesRow() {
        givenSpaceName();
        when(accountDao.findDisplayNameOrId(ACCOUNT_ID)).thenReturn("Bob");
        when(memberDao.lockAndListBySpaceAndAccounts(SPACE_ID, List.of(ACCOUNT_ID)))
                .thenReturn(List.of(member(ProjectSpaceRole.USER.getValue())));
        when(memberDao.countBySpaceAndRolesExcept(
                eq(SPACE_ID), eq(Set.of(ProjectSpaceRole.OWNER)), anyCollection()))
                .thenReturn(1L);

        repo.remove(SPACE_ID, ACCOUNT_ID);

        verify(memberDao).deleteBySpaceAndAccount(SPACE_ID, ACCOUNT_ID);
        var audit = capturedAudit();
        assertInstanceOf(MemberRemovedData.class, audit.data());
        assertEquals("Bob", audit.objectLabel());
    }

    @Test
    void remove_lastOwnerIsRejected() {
        givenSpaceName();
        when(memberDao.lockAndListBySpaceAndAccounts(SPACE_ID, List.of(ACCOUNT_ID)))
                .thenReturn(List.of(member(ProjectSpaceRole.OWNER.getValue())));
        when(memberDao.countBySpaceAndRolesExcept(
                eq(SPACE_ID), eq(Set.of(ProjectSpaceRole.OWNER)), anyCollection()))
                .thenReturn(0L);

        assertThrows(RuntimeException.class, () -> repo.remove(SPACE_ID, ACCOUNT_ID));

        verify(memberDao, never()).deleteBySpaceAndAccount(any(), any());
        verifyNoInteractions(audits);
    }

    @Test
    void removeByIds_ignoresEmptyInput() {
        repo.removeByIds(SPACE_ID, List.of());

        verifyNoInteractions(memberDao, audits, dao);
    }

    @Test
    void removeByIds_publishesOneAuditPerMember() {
        givenSpaceName();
        when(memberDao.lockAndListBySpaceAndAccounts(eq(SPACE_ID), any()))
                .thenReturn(List.of(member(ProjectSpaceRole.USER.getValue())));
        when(memberDao.countBySpaceAndRolesExcept(
                eq(SPACE_ID), eq(Set.of(ProjectSpaceRole.OWNER)), anyCollection()))
                .thenReturn(1L);
        givenAccountName();

        repo.removeByIds(SPACE_ID, List.of(ACCOUNT_ID));

        verify(memberDao).deleteBySpaceAndAccounts(SPACE_ID, List.of(ACCOUNT_ID));
        assertInstanceOf(MemberRemovedData.class, capturedAudit().data());
    }

    /**
     * The row lock in {@code lockAndListBySpaceAndAccounts} only holds for the transaction: without it the last-owner
     * check races a concurrent patch and a partial batch can be committed.
     */
    @Test
    void batchWritesRunInATransaction() throws NoSuchMethodException {
        assertNotNull(ProjectSpaceMemberRepo.class
                .getMethod("add", Long.class, ProjectSpaceMemberPatchForm.class)
                .getAnnotation(Transactional.class));
        assertNotNull(ProjectMemberRepo.class
                .getMethod("setMembers", Long.class, ProjectMemberPatchForm.class)
                .getAnnotation(Transactional.class));
    }
}
