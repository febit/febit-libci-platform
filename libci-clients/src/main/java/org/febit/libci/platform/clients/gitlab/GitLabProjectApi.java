/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitlab;

import org.febit.common.rest.client.service.annotation.RequestParamForm;
import org.febit.lang.protocol.IResponse;
import org.febit.lang.protocol.Page;
import org.febit.lang.protocol.Pagination;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.service.annotation.DeleteExchange;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;
import org.springframework.web.service.annotation.PostExchange;

import org.febit.libci.platform.clients.gitlab.model.GitLabMemberCreateForm;
import org.febit.libci.platform.clients.gitlab.model.GitLabProject;
import org.febit.libci.platform.clients.gitlab.model.GitLabProjectFilter;
import org.febit.libci.platform.clients.gitlab.model.GitLabProjectMember;

@HttpExchange(
        value = GitLabApi.PROJECTS,
        accept = GitLabApi.ACCEPT_JSON
)
public interface GitLabProjectApi {

    @GetExchange(url = "/{project}")
    IResponse<GitLabProject> get(GitLabSubject.WithProject project);

    @GetExchange
    IResponse<Page<GitLabProject>> search(
            GitLabSubject subject,
            Pagination pagination,
            @RequestParamForm GitLabProjectFilter filter
    );

    @PostExchange(url = "/{project}/members")
    IResponse<GitLabProjectMember> addMember(
            GitLabSubject.WithProject project,
            @RequestBody GitLabMemberCreateForm body
    );

    @DeleteExchange(url = "/{project}/members/{userId}")
    IResponse<Void> removeMember(
            GitLabSubject.WithProject project,
            @PathVariable("userId") long userId
    );
}
