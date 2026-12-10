/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitlab;

import org.febit.lang.protocol.IResponse;
import org.febit.lang.protocol.Page;
import org.febit.lang.protocol.Pagination;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.service.annotation.DeleteExchange;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;
import org.springframework.web.service.annotation.PostExchange;

import org.febit.libci.platform.clients.gitlab.config.EncodedPath;
import org.febit.libci.platform.clients.gitlab.model.GitLabTag;
import org.febit.libci.platform.clients.gitlab.model.GitLabTagCreateForm;

@HttpExchange(
        value = GitLabApi.PROJECTS,
        accept = GitLabApi.ACCEPT_JSON
)
public interface GitLabTagApi {

    @GetExchange(url = "/{project}/repository/tags")
    IResponse<Page<GitLabTag>> list(GitLabSubject.WithProject project, Pagination pagination);

    @GetExchange(url = "/{project}/repository/tags/{tag}")
    IResponse<GitLabTag> get(GitLabSubject.WithProject project, @EncodedPath("tag") String tag);

    @PostExchange(url = "/{project}/repository/tags")
    IResponse<GitLabTag> create(
            GitLabSubject.WithProject project,
            @RequestBody GitLabTagCreateForm body
    );

    @DeleteExchange(url = "/{project}/repository/tags/{tag}")
    IResponse<Void> delete(GitLabSubject.WithProject project, @EncodedPath("tag") String tag);
}
