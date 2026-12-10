/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitlab;

import org.febit.lang.protocol.IResponse;
import org.febit.lang.protocol.Page;
import org.febit.lang.protocol.Pagination;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;
import org.springframework.web.service.annotation.PostExchange;

import org.febit.libci.platform.clients.gitlab.model.GitLabCommitStatus;
import org.febit.libci.platform.clients.gitlab.model.GitLabStatusCreateForm;

@HttpExchange(
        value = GitLabApi.PROJECTS,
        accept = GitLabApi.ACCEPT_JSON
)
public interface GitLabCommitStatusApi {

    @PostExchange(url = "/{project}/statuses/{sha}")
    IResponse<GitLabCommitStatus> create(
            GitLabSubject.WithProject project,
            @PathVariable("sha") String sha,
            @RequestBody GitLabStatusCreateForm body
    );

    @GetExchange(url = "/{project}/repository/commits/{sha}/statuses")
    IResponse<Page<GitLabCommitStatus>> list(
            GitLabSubject.WithProject project,
            @PathVariable("sha") String sha,
            Pagination pagination
    );
}
