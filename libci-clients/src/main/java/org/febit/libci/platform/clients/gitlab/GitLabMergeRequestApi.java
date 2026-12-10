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
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;

import org.febit.libci.platform.clients.gitlab.model.GitLabMergeRequest;
import org.febit.libci.platform.clients.gitlab.model.GitLabMergeRequestFilter;

@HttpExchange(
        value = GitLabApi.PROJECTS,
        accept = GitLabApi.ACCEPT_JSON
)
public interface GitLabMergeRequestApi {

    @GetExchange(url = "/{project}/merge_requests")
    IResponse<Page<GitLabMergeRequest>> list(
            GitLabSubject.WithProject project,
            Pagination pagination,
            @RequestParamForm GitLabMergeRequestFilter filter
    );

    @GetExchange(url = "/{project}/merge_requests/{iid}")
    IResponse<GitLabMergeRequest> get(
            GitLabSubject.WithProject project,
            @PathVariable("iid") long iid
    );
}
