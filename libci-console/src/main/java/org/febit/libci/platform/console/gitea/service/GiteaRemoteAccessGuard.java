/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.gitea.service;

import org.febit.boot.util.Errors;
import org.springframework.stereotype.Service;

import org.febit.libci.platform.clients.gitea.GiteaRepoApi;
import org.febit.libci.platform.clients.gitea.model.GiteaRepoSubject;
import org.febit.libci.platform.common.security.SecretString;
import org.febit.libci.platform.console.service.GitInstanceCache;
import org.febit.libci.platform.console.util.GiteaErrors;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class GiteaRemoteAccessGuard {

    private final GiteaRepoApi repoApi;
    private final GitInstanceCache instanceCache;

    public void requireMaintainer(Long gitInstanceId, SecretString token, String repoPath) {
        // Gitea exposes this capability as `permissions.admin`; it is the same normalized Maintainer threshold
        // used for GitLab (`access_level >= 40`) at the import boundary.
        var slash = repoPath.lastIndexOf('/');
        Errors.BAD_REQUEST.whenFalse(
                slash > 0 && slash < repoPath.length() - 1,
                "Gitea repo path must be owner/repo: {0}",
                repoPath
        );
        var subject = GiteaRepoSubject.builder()
                .baseUrl(instanceCache.apiBaseUrl(gitInstanceId))
                .accessToken(token)
                .owner(repoPath.substring(0, slash))
                .repo(repoPath.substring(slash + 1))
                .build();
        var response = repoApi.get(subject);
        GiteaErrors.ofDelegate(response.getStatus()).failedFrom(response, "verify repository access");
        var repo = response.getData();
        var permissions = repo == null ? null : repo.permissions();
        Errors.FORBIDDEN.whenFalse(
                permissions != null && Boolean.TRUE.equals(permissions.admin()),
                "Current user must have Maintainer role on Gitea repository {0}",
                repoPath
        );
    }
}
