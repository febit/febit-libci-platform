/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitea;

import org.febit.lang.protocol.IResponse;
import org.febit.lang.protocol.Page;
import org.febit.lang.protocol.Pagination;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.service.annotation.DeleteExchange;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;
import org.springframework.web.service.annotation.PostExchange;

import org.febit.libci.platform.clients.gitea.config.SubPath;
import org.febit.libci.platform.clients.gitea.model.GiteaTag;
import org.febit.libci.platform.clients.gitea.model.GiteaTagCreateForm;

@HttpExchange(
        value = GiteaApi.REPOS,
        accept = GiteaApi.ACCEPT_JSON
)
public interface GiteaTagApi {

    @GetExchange(url = "/{owner}/{repo}/tags")
    IResponse<Page<GiteaTag>> list(GiteaSubject.WithRepo repo, Pagination pagination);

    @GetExchange(url = "/{owner}/{repo}/tags")
    IResponse<GiteaTag> get(GiteaSubject.WithRepo repo, @SubPath String tag);

    @PostExchange(url = "/{owner}/{repo}/tags")
    IResponse<GiteaTag> create(GiteaSubject.WithRepo repo, @RequestBody GiteaTagCreateForm body);

    @DeleteExchange(url = "/{owner}/{repo}/tags")
    IResponse<Void> delete(GiteaSubject.WithRepo repo, @SubPath String tag);
}
