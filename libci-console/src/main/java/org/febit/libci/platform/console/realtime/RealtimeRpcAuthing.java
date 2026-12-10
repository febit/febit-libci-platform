/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.realtime;

import org.springframework.stereotype.Component;

import org.febit.libci.platform.common.auth.PermissionAuthService;
import org.febit.libci.platform.common.domain.access.Access;
import org.febit.libci.platform.common.domain.access.PipelineAccess;
import org.febit.libci.platform.common.domain.access.RunnerAccess;
import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.common.domain.auth.ResourceType;
import org.febit.libci.platform.common.domain.runner.RunnerScope;
import org.febit.libci.platform.console.auth.AuthingCache;
import org.febit.libci.platform.console.model.runner.ScopedRunnerStub;
import org.febit.libci.platform.console.repository.dao.RunnerDao;
import org.febit.libci.platform.jmodel.po.RunnerPO;

import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

@Slf4j
@Component
@lombok.RequiredArgsConstructor
public class RealtimeRpcAuthing {

    private final AuthingCache authingCache;
    private final PermissionAuthService permissionAuthService;
    private final RunnerDao runnerDao;

    public boolean canViewPipeline(AppAuth auth, long pipelineId) {
        if (permissionAuthService.isAdmin(auth)) {
            return true;
        }
        var projectId = resolveProjectId(ResourceType.PIPELINE, pipelineId);
        if (projectId == null) {
            return false;
        }
        var allowed = hasAccess(auth.sid(), projectId, PipelineAccess.VIEW);
        if (!allowed) {
            log.debug(
                    "[Realtime] Pipeline view denied userId={}, pipelineId={}, projectId={}",
                    auth.sid(), pipelineId, projectId
            );
        }
        return allowed;
    }

    public boolean canViewRunner(AppAuth auth, long runnerId) {
        if (permissionAuthService.isAdmin(auth)) {
            return true;
        }
        var po = runnerDao.findById(runnerId);
        if (po == null) {
            return false;
        }
        var stub = buildRunnerStub(po);
        var projectId = resolveProjectId(ResourceType.RUNNER, stub);
        if (projectId == null) {
            return false;
        }
        var allowed = hasAccess(auth.sid(), projectId, RunnerAccess.VIEW);
        if (!allowed) {
            log.debug(
                    "[Realtime] Runner view denied userId={}, runnerId={}, projectId={}",
                    auth.sid(), runnerId, projectId
            );
        }
        return allowed;
    }

    private ScopedRunnerStub buildRunnerStub(RunnerPO po) {
        var scope = po.getScope();
        if (scope == RunnerScope.SYSTEM) {
            return new ScopedRunnerStub.System(po.getId());
        }
        if (scope == RunnerScope.PROJECT) {
            return new ScopedRunnerStub.Project(po.getProjectId(), po.getId());
        }
        return new ScopedRunnerStub.GitRepo(po.getGitRepoId(), po.getId());
    }

    private boolean hasAccess(
            Long accountId, Long projectId, Access access
    ) {
        var roles = authingCache.projectRoleOf(projectId, accountId);
        return roles.stream().anyMatch(role -> role.has(access));
    }

    @Nullable
    private Long resolveProjectId(ResourceType resType, Object instanceId) {
        try {
            return authingCache.resolveProjectId(resType, instanceId);
        } catch (Exception e) {
            log.warn("[Realtime] Failed to resolve projectId resource={}, id={}", resType, instanceId, e);
            return null;
        }
    }

}
