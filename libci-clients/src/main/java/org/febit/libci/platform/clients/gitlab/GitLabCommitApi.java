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
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;

import org.febit.libci.platform.clients.gitlab.model.GitLabCommit;
import org.febit.libci.platform.clients.gitlab.model.GitLabCommitFilter;

@HttpExchange(
        value = GitLabApi.PROJECTS,
        accept = GitLabApi.ACCEPT_JSON
)
public interface GitLabCommitApi {

    @GetExchange(url = "/{project}/repository/commits")
    IResponse<Page<GitLabCommit>> list(
            GitLabSubject.WithProject project,
            Pagination pagination,
            @RequestParamForm GitLabCommitFilter filter
    );
}
