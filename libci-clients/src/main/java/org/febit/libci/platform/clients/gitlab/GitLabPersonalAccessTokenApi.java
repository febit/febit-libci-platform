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

import org.febit.libci.platform.clients.gitlab.model.GitLabPersonalAccessToken;
import org.febit.libci.platform.clients.gitlab.model.GitLabPersonalAccessTokenCreateForm;

@HttpExchange(
        value = GitLabApi.API,
        accept = GitLabApi.ACCEPT_JSON
)
public interface GitLabPersonalAccessTokenApi {

    @GetExchange(url = "/personal_access_tokens")
    IResponse<Page<GitLabPersonalAccessToken>> list(GitLabSubject subject, Pagination pagination);

    @PostExchange(url = "/users/{userId}/personal_access_tokens")
    IResponse<GitLabPersonalAccessToken> create(
            GitLabSubject subject,
            @PathVariable("userId") long userId,
            @RequestBody GitLabPersonalAccessTokenCreateForm body
    );

    @DeleteExchange(url = "/personal_access_tokens/{id}")
    IResponse<Void> delete(GitLabSubject subject, @PathVariable("id") long id);
}
