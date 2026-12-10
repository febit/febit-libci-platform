/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitlab;

import org.febit.lang.protocol.IResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;

import org.febit.libci.platform.clients.gitlab.model.GitLabUser;

@HttpExchange(
        value = GitLabApi.API,
        accept = GitLabApi.ACCEPT_JSON
)
public interface GitLabUserApi {

    @GetExchange("/user")
    IResponse<GitLabUser> get(GitLabSubject subject);

    @GetExchange("/users/{id}")
    IResponse<GitLabUser> getById(
            GitLabSubject subject,
            @PathVariable("id") long id
    );
}
