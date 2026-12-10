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
import org.febit.libci.platform.common.domain.access.GitRepoAccess;
import org.febit.libci.platform.common.domain.access.PipelineAccess;
import org.febit.libci.platform.common.domain.access.ProjectRole;
import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.common.domain.auth.ResourceType;
import org.febit.libci.platform.common.domain.auth.SubjectKind;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProjectAuthingTest {

    @Mock
    private AppAuth auth;
    @Mock
    private AuthingCache cache;
    @Mock
    private PermissionAuthService permissionAuthService;

    @InjectMocks
    private ProjectAuthing authing;

    @BeforeEach
    void signedInAsAccount() {
        lenient().when(auth.kind()).thenReturn(SubjectKind.USER);
    }

    private void admin(boolean isAdmin) {
        when(permissionAuthService.isAdmin(any(AppAuth.class))).thenReturn(isAdmin);
    }

    @Test
    void isAdmin_delegatesToAuthService() {
        admin(true);
        assertTrue(authing.isAdmin());
        admin(false);
        assertFalse(authing.isAdmin());
    }

    @Test
    void accountId_returnsAuthSid() {
        when(auth.sid()).thenReturn(123L);
        assertEquals(123L, authing.accountId());
    }

    @Test
    void accountId_rejectsMachineSubject() {
        when(auth.kind()).thenReturn(SubjectKind.RUNNER);

        assertThrows(RuntimeException.class, () -> authing.accountId());
    }

    @Test
    void myRoles_delegatesToCache() {
        when(cache.projectRoleOf(eq(7L), anyLong())).thenReturn(Set.of(ProjectRole.OWNER));
        assertThat(authing.myRoles(7L)).containsExactly(ProjectRole.OWNER);
    }

    @Nested
    class ProjectResource {

        @Test
        void hasNullProjectDenied() {
            when(cache.resolveProjectId(ResourceType.PROJECT, 99L)).thenReturn(null);
            assertFalse(authing.project().has(PipelineAccess.VIEW, 99L));
        }

        @Test
        void hasAdminBypassesRoles() {
            admin(true);
            when(cache.resolveProjectId(ResourceType.PROJECT, 99L)).thenReturn(7L);
            assertTrue(authing.project().has(PipelineAccess.MANAGE, 99L));
        }

        @Test
        void hasRoleGrants() {
            admin(false);
            when(cache.resolveProjectId(ResourceType.PROJECT, 99L)).thenReturn(7L);
            when(cache.projectRoleOf(eq(7L), anyLong())).thenReturn(Set.of(ProjectRole.VIEWER));
            assertTrue(authing.project().has(PipelineAccess.VIEW, 99L));
        }

        @Test
        void hasRoleDenies() {
            admin(false);
            when(cache.resolveProjectId(ResourceType.PROJECT, 99L)).thenReturn(7L);
            when(cache.projectRoleOf(eq(7L), anyLong())).thenReturn(Set.of(ProjectRole.VIEWER));
            assertFalse(authing.project().has(PipelineAccess.MANAGE, 99L));
        }

        @Test
        void webhooksResolveProjectByWebhookId() {
            admin(false);
            when(cache.resolveProjectId(ResourceType.GIT_WEBHOOK, 55L)).thenReturn(7L);
            when(cache.projectRoleOf(eq(7L), anyLong())).thenReturn(Set.of(ProjectRole.OWNER));

            assertTrue(authing.webhooks().has(GitRepoAccess.MANAGE_INTEGRATION, 55L));
        }

        @Test
        void ensureGrantsDoesNotThrow() {
            admin(false);
            when(cache.resolveProjectId(ResourceType.PROJECT, 99L)).thenReturn(7L);
            when(cache.projectRoleOf(eq(7L), anyLong())).thenReturn(Set.of(ProjectRole.VIEWER));
            assertDoesNotThrow(() -> authing.project().ensure(PipelineAccess.VIEW, 99L));
        }

        @Test
        void ensureDeniedThrows() {
            admin(false);
            when(cache.resolveProjectId(ResourceType.PROJECT, 99L)).thenReturn(7L);
            when(cache.projectRoleOf(eq(7L), anyLong())).thenReturn(Set.of(ProjectRole.VIEWER));
            assertThrows(RuntimeException.class, () -> authing.project().ensure(PipelineAccess.MANAGE, 99L));
        }
    }
}
