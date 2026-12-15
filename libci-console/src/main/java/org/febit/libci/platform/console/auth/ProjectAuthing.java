/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.auth;

import org.springframework.stereotype.Service;

import org.febit.libci.platform.common.annotation.VisibleForTesting;
import org.febit.libci.platform.common.auth.Auths;
import org.febit.libci.platform.common.auth.PermissionAuthService;
import org.febit.libci.platform.common.domain.access.Access;
import org.febit.libci.platform.common.domain.access.ProjectRole;
import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.common.domain.auth.ResourceType;
import org.febit.libci.platform.console.model.runner.ScopedRunnerStub;
import org.febit.libci.platform.console.util.ConsoleErrors;

import lombok.experimental.Accessors;
import org.jspecify.annotations.Nullable;

import java.util.Set;
import java.util.UUID;

@Service
@lombok.RequiredArgsConstructor
@Accessors(fluent = true)
public class ProjectAuthing {

    @lombok.Getter
    public final ProjectResource<Long, Access> project = new ProjectResource<>(ResourceType.PROJECT);
    @lombok.Getter
    public final ProjectResource<Long, Access> gitRepos = new ProjectResource<>(ResourceType.GIT_REPO);
    @lombok.Getter
    public final ProjectResource<Long, Access> webhooks = new ProjectResource<>(ResourceType.GIT_WEBHOOK);
    @lombok.Getter
    public final ProjectResource<ScopedRunnerStub, Access> runners = new ProjectResource<>(ResourceType.RUNNER);
    @lombok.Getter
    public final ProjectResource<Long, Access> pipelinePlans = new ProjectResource<>(ResourceType.PIPELINE_PLAN);
    @lombok.Getter
    public final ProjectResource<Long, Access> jobs = new ProjectResource<>(ResourceType.JOB);
    @lombok.Getter
    public final ProjectResource<Long, Access> pipeline = new ProjectResource<>(ResourceType.PIPELINE);
    @lombok.Getter
    public final ProjectResource<UUID, Access> stages = new ProjectResource<>(ResourceType.STAGE);
    @lombok.Getter
    public final ProjectResource<UUID, Access> jobAttempts = new ProjectResource<>(ResourceType.JOB_ATTEMPT);

    private final AppAuth auth;
    private final AuthingCache cache;
    private final PermissionAuthService permissionAuthService;

    public boolean isAdmin() {
        return permissionAuthService.isAdmin(auth);
    }

    public long accountId() {
        var accountId = Auths.accountIdOf(auth);
        if (accountId == null) {
            throw ConsoleErrors.CONSOLE_ACCESS_DENIED.exception("No account behind subject: {0}", auth.identifier());
        }
        return accountId;
    }

    @VisibleForTesting
    boolean has(Access access, @Nullable Long projectId) {
        if (projectId == null) {
            return false;
        }
        if (isAdmin()) {
            return true;
        }
        var accountId = Auths.accountIdOf(auth);
        if (accountId == null) {
            return false;
        }
        var roles = cache.projectRoleOf(projectId, accountId);
        return roles.stream().anyMatch(role -> role.has(access));
    }

    public Set<ProjectRole> myRoles(long projectId) {
        var accountId = Auths.accountIdOf(auth);
        return accountId == null ? Set.of() : cache.projectRoleOf(projectId, accountId);
    }

    public final class ProjectResource<I, A extends Access> {

        private final ResourceType module;

        ProjectResource(ResourceType module) {
            this.module = module;
        }

        public void ensure(A access, I instanceId) {
            ConsoleErrors.CONSOLE_ACCESS_DENIED.whenFalse(
                    has(access, instanceId),
                    "No access {0} on domain {1} instance {2}",
                    access.getValue(), module.getValue(), instanceId
            );
        }

        public boolean has(A access, I instanceId) {
            var projectId = cache.resolveProjectId(module, instanceId);
            return ProjectAuthing.this.has(access, projectId);
        }
    }
}
