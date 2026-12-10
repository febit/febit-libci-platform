/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.gitlab.service;

import org.febit.boot.util.Errors;
import org.springframework.stereotype.Service;

import org.febit.libci.platform.clients.gitlab.GitLabProjectApi;
import org.febit.libci.platform.clients.gitlab.model.GitLabAccessLevel;
import org.febit.libci.platform.clients.gitlab.model.GitLabProject;
import org.febit.libci.platform.clients.gitlab.model.GitLabProjectSubject;
import org.febit.libci.platform.common.security.SecretString;
import org.febit.libci.platform.console.util.GitLabErrors;

import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;

@Service
@RequiredArgsConstructor
public class GitLabRemoteAccessGuard {

    private final GitLabProjectApi projectApi;
    private final GitLabInstanceResolver instances;

    public void requireMaintainer(Long gitInstanceId, SecretString token, String projectPath) {
        var instance = instances.require(gitInstanceId);
        var subject = GitLabProjectSubject.builder()
                .baseUrl(instance.apiBaseUrl())
                .bearerToken(token)
                .project(projectPath)
                .build();
        var response = projectApi.get(subject);
        GitLabErrors.ofDelegate(response.getStatus()).failedFrom(response, "verify project access");
        var level = accessLevelOf(response.getData());
        Errors.FORBIDDEN.whenFalse(
                level != null && level.atLeast(GitLabAccessLevel.MAINTAINER),
                "Current user must have Maintainer role on GitLab project {0}",
                projectPath
        );
    }

    @Nullable
    private static GitLabAccessLevel accessLevelOf(@Nullable GitLabProject project) {
        if (project == null || project.permissions() == null) {
            return null;
        }
        var direct = levelOf(project.permissions().projectAccess());
        var group = levelOf(project.permissions().groupAccess());
        if (direct == null) {
            return group;
        }
        if (group == null) {
            return direct;
        }
        return direct.atLeast(group) ? direct : group;
    }

    @Nullable
    private static GitLabAccessLevel levelOf(GitLabProject.Permissions.@Nullable Access access) {
        return access == null ? null : access.accessLevel();
    }
}
