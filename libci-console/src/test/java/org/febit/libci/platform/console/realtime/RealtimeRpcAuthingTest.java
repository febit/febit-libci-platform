/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.realtime;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.febit.libci.platform.common.auth.PermissionAuthService;
import org.febit.libci.platform.common.domain.access.ProjectRole;
import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.common.domain.auth.ResourceType;
import org.febit.libci.platform.common.domain.runner.RunnerScope;
import org.febit.libci.platform.console.auth.AuthingCache;
import org.febit.libci.platform.console.repository.dao.RunnerDao;
import org.febit.libci.platform.jmodel.po.RunnerPO;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RealtimeRpcAuthingTest {

    @Mock
    private AuthingCache cache;
    @Mock
    private PermissionAuthService permissionAuthService;
    @Mock
    private RunnerDao runnerDao;

    @InjectMocks
    private RealtimeRpcAuthing authing;

    private static AppAuth auth() {
        return mock(AppAuth.class);
    }

    private static AppAuth authOf(long sid) {
        var a = mock(AppAuth.class);
        when(a.sid()).thenReturn(sid);
        return a;
    }

    private static RunnerPO projectScopeRunner() {
        var po = new RunnerPO();
        po.setId(5L);
        po.setScope(RunnerScope.PROJECT);
        return po;
    }

    private void admin(boolean isAdmin) {
        when(permissionAuthService.isAdmin(any(AppAuth.class))).thenReturn(isAdmin);
    }

    @Nested
    class PipelineView {

        @Test
        void adminBypasses() {
            admin(true);
            assertTrue(authing.canViewPipeline(auth(), 42L));
        }

        @Test
        void unresolvedProjectDenied() {
            admin(false);
            when(cache.resolveProjectId(ResourceType.PIPELINE, 42L)).thenReturn(null);
            assertFalse(authing.canViewPipeline(auth(), 42L));
        }

        @Test
        void resolveFailureDenied() {
            admin(false);
            when(cache.resolveProjectId(ResourceType.PIPELINE, 42L)).thenThrow(new RuntimeException("boom"));
            assertFalse(authing.canViewPipeline(auth(), 42L));
        }

        @Test
        void roleGrantsView() {
            admin(false);
            when(cache.resolveProjectId(ResourceType.PIPELINE, 42L)).thenReturn(7L);
            when(cache.projectRoleOf(7L, 1L)).thenReturn(Set.of(ProjectRole.VIEWER));
            assertTrue(authing.canViewPipeline(authOf(1L), 42L));
        }

        @Test
        void roleLacksView() {
            admin(false);
            when(cache.resolveProjectId(ResourceType.PIPELINE, 42L)).thenReturn(7L);
            when(cache.projectRoleOf(7L, 1L)).thenReturn(Set.of());
            assertFalse(authing.canViewPipeline(authOf(1L), 42L));
        }
    }

    @Nested
    class RunnerView {

        @Test
        void adminBypasses() {
            admin(true);
            assertTrue(authing.canViewRunner(auth(), 5L));
        }

        @Test
        void missingRunnerDenied() {
            admin(false);
            when(runnerDao.findById(5L)).thenReturn(null);
            assertFalse(authing.canViewRunner(auth(), 5L));
        }

        @Test
        void unresolvedProjectDenied() {
            admin(false);
            var po = projectScopeRunner();
            when(runnerDao.findById(5L)).thenReturn(po);
            when(cache.resolveProjectId(eq(ResourceType.RUNNER), any())).thenReturn(null);
            assertFalse(authing.canViewRunner(auth(), 5L));
        }

        @Test
        void resolveFailureDenied() {
            admin(false);
            var po = projectScopeRunner();
            when(runnerDao.findById(5L)).thenReturn(po);
            when(cache.resolveProjectId(eq(ResourceType.RUNNER), any())).thenThrow(new RuntimeException("boom"));
            assertFalse(authing.canViewRunner(auth(), 5L));
        }

        @Test
        void roleGrantsView() {
            admin(false);
            var po = projectScopeRunner();
            when(runnerDao.findById(5L)).thenReturn(po);
            when(cache.resolveProjectId(eq(ResourceType.RUNNER), any())).thenReturn(7L);
            when(cache.projectRoleOf(7L, 1L)).thenReturn(Set.of(ProjectRole.VIEWER));
            assertTrue(authing.canViewRunner(authOf(1L), 5L));
        }

        @Test
        void roleLacksView() {
            admin(false);
            var po = projectScopeRunner();
            when(runnerDao.findById(5L)).thenReturn(po);
            when(cache.resolveProjectId(eq(ResourceType.RUNNER), any())).thenReturn(7L);
            when(cache.projectRoleOf(7L, 1L)).thenReturn(Set.of());
            assertFalse(authing.canViewRunner(authOf(1L), 5L));
        }

        @Test
        void systemScopeResolvesViaStub() {
            admin(false);
            var po = new RunnerPO();
            po.setId(5L);
            po.setScope(RunnerScope.SYSTEM);
            when(runnerDao.findById(5L)).thenReturn(po);
            when(cache.resolveProjectId(eq(ResourceType.RUNNER), any())).thenReturn(7L);
            when(cache.projectRoleOf(7L, 1L)).thenReturn(Set.of(ProjectRole.VIEWER));
            assertTrue(authing.canViewRunner(authOf(1L), 5L));
        }

        @Test
        void repoScopeResolvesViaStub() {
            admin(false);
            var po = new RunnerPO();
            po.setId(5L);
            po.setScope(RunnerScope.GIT_REPO);
            when(runnerDao.findById(5L)).thenReturn(po);
            when(cache.resolveProjectId(eq(ResourceType.RUNNER), any())).thenReturn(7L);
            when(cache.projectRoleOf(7L, 1L)).thenReturn(Set.of(ProjectRole.VIEWER));
            assertTrue(authing.canViewRunner(authOf(1L), 5L));
        }
    }
}
