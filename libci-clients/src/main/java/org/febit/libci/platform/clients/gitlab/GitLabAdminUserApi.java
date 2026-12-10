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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.service.annotation.DeleteExchange;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;
import org.springframework.web.service.annotation.PostExchange;
import org.springframework.web.service.annotation.PutExchange;

import org.febit.libci.platform.clients.gitlab.model.GitLabUser;
import org.febit.libci.platform.clients.gitlab.model.GitLabUserCreateForm;
import org.febit.libci.platform.clients.gitlab.model.GitLabUserFilter;
import org.febit.libci.platform.clients.gitlab.model.GitLabUserUpdateForm;

@HttpExchange(
        value = GitLabApi.USERS,
        accept = GitLabApi.ACCEPT_JSON
)
public interface GitLabAdminUserApi {

    @GetExchange
    IResponse<Page<GitLabUser>> search(
            GitLabSubject subject,
            Pagination pagination,
            @RequestParamForm GitLabUserFilter filter
    );

    @PostExchange
    IResponse<GitLabUser> create(
            GitLabSubject subject,
            @RequestBody GitLabUserCreateForm body
    );

    @PutExchange(url = "/{id}")
    IResponse<GitLabUser> update(
            GitLabSubject subject,
            @PathVariable("id") long id,
            @RequestBody GitLabUserUpdateForm body
    );

    @DeleteExchange(url = "/{id}")
    IResponse<Void> delete(
            GitLabSubject subject,
            @PathVariable("id") long id,
            @RequestParam(name = "hard_delete", required = false) Boolean hardDelete
    );
}
