/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitea;

import org.febit.lang.protocol.IResponse;
import org.febit.lang.protocol.Page;
import org.febit.lang.protocol.Pagination;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;

import org.febit.libci.platform.clients.gitea.config.SubPath;
import org.febit.libci.platform.clients.gitea.model.GiteaBranch;

@HttpExchange(
        value = GiteaApi.REPOS,
        accept = GiteaApi.ACCEPT_JSON
)
public interface GiteaBranchApi {

    @GetExchange(url = "/{owner}/{repo}/branches")
    IResponse<Page<GiteaBranch>> list(
            GiteaSubject.WithRepo repo,
            Pagination pagination,
            @RequestParam(name = "q", required = false) String q
    );

    @GetExchange(url = "/{owner}/{repo}/branches")
    IResponse<GiteaBranch> get(GiteaSubject.WithRepo repo, @SubPath String branch);
}
