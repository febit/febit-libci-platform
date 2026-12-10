/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitea;

import org.febit.common.rest.client.service.annotation.RequestParamForm;
import org.febit.lang.protocol.IResponse;
import org.febit.lang.protocol.Page;
import org.febit.lang.protocol.Pagination;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;

import org.febit.libci.platform.clients.gitea.model.GiteaPullRequest;
import org.febit.libci.platform.clients.gitea.model.GiteaPullRequestFilter;

@HttpExchange(
        value = GiteaApi.REPOS,
        accept = GiteaApi.ACCEPT_JSON
)
public interface GiteaPullRequestApi {

    @GetExchange(url = "/{owner}/{repo}/pulls")
    IResponse<Page<GiteaPullRequest>> list(
            GiteaSubject.WithRepo repo,
            Pagination pagination,
            @RequestParamForm GiteaPullRequestFilter filter,
            @RequestParam(name = "state", required = false) String state
    );

    @GetExchange(url = "/{owner}/{repo}/pulls/{index}")
    IResponse<GiteaPullRequest> get(
            GiteaSubject.WithRepo repo,
            @PathVariable("index") Long index
    );
}
