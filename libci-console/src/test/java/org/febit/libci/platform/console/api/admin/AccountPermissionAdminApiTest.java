/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.api.admin;

import org.febit.lang.protocol.BusinessException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.febit.libci.platform.common.auth.PermissionAuthService;
import org.febit.libci.platform.common.auth.PermissionCodes;
import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.console.assembler.AccountPermissionAssembler;
import org.febit.libci.platform.console.model.auth.PermissionAuthorizeForm;
import org.febit.libci.platform.console.repository.AccountPermissionRepo;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AccountPermissionAdminApiTest {

    @Mock
    private AccountPermissionRepo repo;
    @Mock
    private AccountPermissionAssembler assembler;
    @Mock
    private AppAuth auth;
    @Mock
    private PermissionAuthService permissionAuthService;

    @InjectMocks
    private AccountPermissionAdminApi api;

    private static PermissionAuthorizeForm form(Set<String> permissions) {
        var form = mock(PermissionAuthorizeForm.class);
        when(form.getPermissions()).thenReturn(permissions);
        return form;
    }

    @Test
    void addRejectsGrantingAdminForMaintenanceCaller() {
        when(permissionAuthService.isAdmin(auth)).thenReturn(false);

        assertThatThrownBy(() -> api.add(1L, form(Set.of(PermissionCodes.ADMIN))))
                .isInstanceOf(BusinessException.class);

        verify(repo, never()).add(eq(1L), eq(Set.of(PermissionCodes.ADMIN)));
    }

    @Test
    void addAllowsGrantingAdminForAdminCaller() {
        when(permissionAuthService.isAdmin(auth)).thenReturn(true);

        api.add(1L, form(Set.of(PermissionCodes.ADMIN)));

        verify(repo).add(eq(1L), eq(Set.of(PermissionCodes.ADMIN)));
    }

    @Test
    void setRejectsGrantingAdminForMaintenanceCaller() {
        when(permissionAuthService.isAdmin(auth)).thenReturn(false);

        assertThatThrownBy(() -> api.set(1L, form(Set.of(PermissionCodes.ADMIN))))
                .isInstanceOf(BusinessException.class);

        verify(repo, never()).set(eq(1L), eq(Set.of(PermissionCodes.ADMIN)));
    }

    @Test
    void setAllowsGrantingAdminForAdminCaller() {
        when(permissionAuthService.isAdmin(auth)).thenReturn(true);

        api.set(1L, form(Set.of(PermissionCodes.ADMIN)));

        verify(repo).set(eq(1L), eq(Set.of(PermissionCodes.ADMIN)));
    }
}
