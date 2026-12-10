/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository;

import org.febit.boot.permission.PermissionItem;
import org.febit.boot.permission.PermissionManager;
import org.febit.lang.protocol.BusinessException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.febit.libci.platform.common.audit.Audits;
import org.febit.libci.platform.common.auth.AccountAuthCache;
import org.febit.libci.platform.common.auth.PermissionCodes;
import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.common.domain.auth.SubjectKind;
import org.febit.libci.platform.console.repository.dao.AccountDao;
import org.febit.libci.platform.console.repository.dao.AccountLivenessDao;
import org.febit.libci.platform.console.repository.dao.AccountPermissionDao;
import org.febit.libci.platform.jmodel.po.AccountPO;

import java.time.Instant;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AccountPermissionRepoTest {

    @Mock
    private AppAuth auth;
    @Mock
    private AccountPermissionDao dao;
    @Mock
    private PermissionManager permissionManager;
    @Mock
    private AccountAuthCache authCache;
    @Mock
    private AccountLivenessDao livenessDao;
    @Mock
    private AccountDao accountDao;
    @Mock
    private Audits audits;

    @InjectMocks
    private AccountPermissionRepo repo;

    private static AccountPO account(long id) {
        var po = new AccountPO();
        po.setId(id);
        return po;
    }

    private static PermissionItem item(String code) {
        var item = mock(PermissionItem.class);
        when(item.code()).thenReturn(code);
        return item;
    }

    @BeforeEach
    void setUp() {
        lenient().when(accountDao.findValidById(anyLong())).thenAnswer(inv -> account(inv.getArgument(0)));
    }

    @Test
    void listMyPermissionsReturnsTheImplicitCodeForMachineSubjects() {
        when(auth.kind()).thenReturn(SubjectKind.RUNNER);

        assertThat(repo.listMyPermissions()).containsExactly(PermissionCodes.RUNNER);

        verifyNoInteractions(dao);
    }

    @Test
    void listMyPermissionsFallsBackToTheGrantedCodes() {
        when(auth.kind()).thenReturn(SubjectKind.USER);
        when(auth.sid()).thenReturn(9L);
        when(dao.listCodesByAccount(9L)).thenReturn(List.of("a:b:c"));

        assertThat(repo.listMyPermissions()).containsExactly("a:b:c");
    }

    @Test
    void addRejectsWorkloadOnlyPermissions() {

        assertThatThrownBy(() -> repo.add(1L, Set.of(PermissionCodes.RUNNER)))
                .isInstanceOf(BusinessException.class);

        verify(dao, never()).relate(any(), any(), any());
        verifyNoInteractions(audits);
        verifyNoInteractions(livenessDao);
    }

    @Test
    void addRejectsUnknownPermissions() {
        var known = item("known:code");
        when(permissionManager.getAllPermissionItems()).thenReturn(List.of(known));

        assertThatThrownBy(() -> repo.add(1L, Set.of("known:code", "unknown:code")))
                .isInstanceOf(BusinessException.class);

        verify(dao, never()).relate(any(), any(), any());
    }

    @Test
    void addGrantsTheCodesAndRecordsTheAudit() {
        var known = item("known:code");
        when(permissionManager.getAllPermissionItems()).thenReturn(List.of(known));
        when(auth.sid()).thenReturn(9L);

        repo.add(1L, Set.of("known:code"));

        verify(dao).relate(eq(1L), eq(Set.of("known:code")), any());
        verify(livenessDao).touch(eq(9L), any(Instant.class));
        verify(audits).publish(any());
    }

    @Test
    void removeRejectsRevokingTheLastPlatformAdmin() {
        when(dao.hasAdminOtherThan(1L)).thenReturn(false);

        assertThatThrownBy(() -> repo.remove(1L, Set.of(PermissionCodes.ADMIN)))
                .isInstanceOf(BusinessException.class);

        verify(dao, never()).unrelate(any(), any());
        verifyNoInteractions(audits);
    }

    @Test
    void removeUnrelatesWhenAnotherAdminRemains() {
        when(dao.hasAdminOtherThan(1L)).thenReturn(true);
        when(auth.sid()).thenReturn(9L);

        repo.remove(1L, Set.of(PermissionCodes.ADMIN));

        verify(dao).unrelate(1L, Set.of(PermissionCodes.ADMIN));
        verify(authCache).evict(anyLong());
        verify(livenessDao).touch(eq(9L), any(Instant.class));
        verify(audits).publish(any());
    }

    @Test
    void setRejectsDroppingTheLastPlatformAdmin() {
        var known = item("known:code");
        when(permissionManager.getAllPermissionItems()).thenReturn(List.of(known));
        when(dao.hasAnyPermission(1L, List.of(PermissionCodes.ADMIN))).thenReturn(true);
        when(dao.hasAdminOtherThan(1L)).thenReturn(false);

        assertThatThrownBy(() -> repo.set(1L, Set.of("known:code")))
                .isInstanceOf(BusinessException.class);

        verify(dao, never()).fullRelate(any(), any(), any());
    }

    @Test
    void setReplacesTheCodesWhenAnotherAdminRemains() {
        var known = item("known:code");
        when(permissionManager.getAllPermissionItems()).thenReturn(List.of(known));
        when(dao.hasAnyPermission(1L, List.of(PermissionCodes.ADMIN))).thenReturn(true);
        when(dao.hasAdminOtherThan(1L)).thenReturn(true);
        when(auth.sid()).thenReturn(9L);

        repo.set(1L, Set.of("known:code"));

        verify(dao).fullRelate(eq(1L), eq(Set.of("known:code")), any());
        verify(livenessDao).touch(eq(9L), any(Instant.class));
        verify(audits).publish(any());
    }
}
