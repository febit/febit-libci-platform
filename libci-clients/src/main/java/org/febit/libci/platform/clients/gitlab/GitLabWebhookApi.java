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
import org.springframework.web.service.annotation.DeleteExchange;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;
import org.springframework.web.service.annotation.PostExchange;
import org.springframework.web.service.annotation.PutExchange;

import org.febit.libci.platform.clients.gitlab.model.GitLabHook;
import org.febit.libci.platform.clients.gitlab.model.GitLabHookForm;

@HttpExchange(
        value = GitLabApi.PROJECTS,
        accept = GitLabApi.ACCEPT_JSON
)
public interface GitLabWebhookApi {

    @GetExchange(url = "/{project}/hooks")
    IResponse<Page<GitLabHook>> list(GitLabSubject.WithProject project, Pagination pagination);

    @PostExchange(url = "/{project}/hooks")
    IResponse<GitLabHook> create(
            GitLabSubject.WithProject project,
            @RequestBody GitLabHookForm body
    );

    @PutExchange(url = "/{project}/hooks/{id}")
    IResponse<GitLabHook> update(
            GitLabSubject.WithProject project,
            @PathVariable("id") long id,
            @RequestBody GitLabHookForm body
    );

    @GetExchange(url = "/{project}/hooks/{id}")
    IResponse<GitLabHook> get(GitLabSubject.WithProject project, @PathVariable("id") long id);

    @DeleteExchange(url = "/{project}/hooks/{id}")
    IResponse<Void> delete(GitLabSubject.WithProject project, @PathVariable("id") long id);
}
