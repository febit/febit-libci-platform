/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.gitlab.service;

import org.febit.lang.protocol.Page;
import org.febit.lang.protocol.Pagination;
import org.springframework.stereotype.Service;

import org.febit.libci.platform.clients.gitlab.GitLabProjectApi;
import org.febit.libci.platform.clients.gitlab.model.GitLabBaseSubject;
import org.febit.libci.platform.clients.gitlab.model.GitLabProject;
import org.febit.libci.platform.clients.gitlab.model.GitLabProjectFilter;
import org.febit.libci.platform.common.security.SecretString;
import org.febit.libci.platform.console.gitlab.model.GitLabRepoSearchForm;
import org.febit.libci.platform.console.util.GitLabErrors;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@RequiredArgsConstructor
@Slf4j
public class GitLabProxyService {

    private final GitLabProjectApi projectApi;
    private final GitLabInstanceResolver instances;

    public Page<GitLabProject> searchRepositories(
            SecretString gitLabToken,
            Long gitInstanceId,
            Pagination page,
            GitLabRepoSearchForm form
    ) {
        // Membership is the candidate pool; Maintainer+ is enforced by GitLabRemoteAccessGuard before any
        // local binding or upstream write, and by the frontend using project.permissions.
        var filter = GitLabProjectFilter.builder()
                .search(form.getQ())
                .membership(true)
                .build();
        log.debug("[GitLab] searchRepositories instance={}", gitInstanceId);
        var instance = instances.require(gitInstanceId);
        var subject = GitLabBaseSubject.builder()
                .baseUrl(instance.apiBaseUrl())
                .bearerToken(gitLabToken)
                .build();
        var response = projectApi.search(subject, page, filter);
        GitLabErrors.ofDelegate(response.getStatus()).failedFrom(response, "search repositories");
        return response.getData();
    }
}
