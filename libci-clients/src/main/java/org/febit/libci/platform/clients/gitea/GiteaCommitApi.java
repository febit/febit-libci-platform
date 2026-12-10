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
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;

import org.febit.libci.platform.clients.gitea.model.GiteaCommit;
import org.febit.libci.platform.clients.gitea.model.GiteaCommitFilter;

@HttpExchange(
        value = GiteaApi.REPOS,
        accept = GiteaApi.ACCEPT_JSON
)
public interface GiteaCommitApi {

    @GetExchange(url = "/{owner}/{repo}/commits")
    IResponse<Page<GiteaCommit>> list(
            GiteaSubject.WithRepo repo,
            Pagination pagination,
            @RequestParamForm GiteaCommitFilter filter
    );
}
