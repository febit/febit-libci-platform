/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.auth;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.febit.libci.platform.common.auth.PermissionAuthService;
import org.febit.libci.platform.common.domain.access.ProjectSpaceRole;
import org.febit.libci.platform.common.domain.access.SpaceAccess;
import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.common.domain.auth.SubjectKind;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProjectSpaceAuthingTest {

    @Mock
    private AppAuth auth;
    @Mock
    private AuthingCache cache;
    @Mock
    private PermissionAuthService permissionAuthService;

    @InjectMocks
    private ProjectSpaceAuthing authing;

    @BeforeEach
    void signedInAsAccount() {
        lenient().when(auth.kind()).thenReturn(SubjectKind.USER);
    }

    private void admin(boolean isAdmin) {
        when(permissionAuthService.isAdmin(any(AppAuth.class))).thenReturn(isAdmin);
    }

    @Test
    void isAdminDelegatesToAuthService() {
        admin(true);
        assertTrue(authing.isAdmin());
        admin(false);
        assertFalse(authing.isAdmin());
    }

    @Test
    void accountIdReturnsAuthSid() {
        when(auth.sid()).thenReturn(123L);

        assertEquals(123L, authing.accountId());
    }

    @Test
    void myRoleDelegatesToCache() {
        when(cache.spaceRoleOf(eq(21L), anyLong())).thenReturn(ProjectSpaceRole.USER);

        assertEquals(ProjectSpaceRole.USER, authing.myRole(21L));
    }

    @Test
    void requireAdminPassesForAdmin() {
        admin(true);

        assertDoesNotThrow(authing::requireAdmin);
    }

    @Test
    void requireAdminThrowsForNonAdmin() {
        admin(false);

        assertThrows(RuntimeException.class, authing::requireAdmin);
    }

    @Nested
    class SpaceDomain {

        @Test
        void hasAdminBypassesRole() {
            admin(true);

            assertTrue(authing.space().has(SpaceAccess.CREATE_PROJECT, 21L));
        }

        @Test
        void hasRoleGrantsOnlyItsAccesses() {
            admin(false);
            when(cache.spaceRoleOf(eq(21L), anyLong())).thenReturn(ProjectSpaceRole.USER);

            assertTrue(authing.space().has(SpaceAccess.VIEW, 21L));
            assertFalse(authing.space().has(SpaceAccess.CREATE_PROJECT, 21L));
        }

        @Test
        void hasWithoutRoleIsDenied() {
            admin(false);
            when(cache.spaceRoleOf(eq(21L), anyLong())).thenReturn(null);

            assertFalse(authing.space().has(SpaceAccess.VIEW, 21L));
        }

        @Test
        void ensureGrantsDoesNotThrow() {
            admin(false);
            when(cache.spaceRoleOf(eq(21L), anyLong())).thenReturn(ProjectSpaceRole.OWNER);

            assertDoesNotThrow(() -> authing.space().ensure(SpaceAccess.MANAGE_SETTINGS, 21L));
        }

        @Test
        void ensureDeniedThrows() {
            admin(false);
            when(cache.spaceRoleOf(eq(21L), anyLong())).thenReturn(ProjectSpaceRole.USER);

            assertThrows(RuntimeException.class, () -> authing.space().ensure(SpaceAccess.CREATE_PROJECT, 21L));
        }
    }
}
