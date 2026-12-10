/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitlab;

import org.febit.lang.protocol.IResponse;
import org.febit.lang.protocol.Page;
import org.febit.lang.protocol.Pagination;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;

import org.febit.libci.platform.clients.gitlab.config.EncodedPath;
import org.febit.libci.platform.clients.gitlab.model.GitLabBranch;

@HttpExchange(
        value = GitLabApi.PROJECTS,
        accept = GitLabApi.ACCEPT_JSON
)
public interface GitLabBranchApi {

    @GetExchange(url = "/{project}/repository/branches")
    IResponse<Page<GitLabBranch>> list(
            GitLabSubject.WithProject project,
            Pagination pagination,
            @RequestParam(name = "search", required = false) String search
    );

    @GetExchange(url = "/{project}/repository/branches/{branch}")
    IResponse<GitLabBranch> get(
            GitLabSubject.WithProject project,
            @EncodedPath("branch") String branch
    );
}
