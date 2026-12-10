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

import org.febit.libci.platform.clients.gitlab.model.GitLabProjectAccessToken;
import org.febit.libci.platform.clients.gitlab.model.GitLabProjectAccessTokenCreateForm;

@HttpExchange(
        value = GitLabApi.PROJECTS,
        accept = GitLabApi.ACCEPT_JSON
)
public interface GitLabProjectAccessTokenApi {

    @GetExchange(url = "/{project}/access_tokens")
    IResponse<Page<GitLabProjectAccessToken>> list(
            GitLabSubject.WithProject project,
            Pagination pagination
    );

    @PostExchange(url = "/{project}/access_tokens")
    IResponse<GitLabProjectAccessToken> create(
            GitLabSubject.WithProject project,
            @RequestBody GitLabProjectAccessTokenCreateForm body
    );

    @DeleteExchange(url = "/{project}/access_tokens/{tokenId}")
    IResponse<Void> revoke(
            GitLabSubject.WithProject project,
            @PathVariable("tokenId") long tokenId
    );
}
