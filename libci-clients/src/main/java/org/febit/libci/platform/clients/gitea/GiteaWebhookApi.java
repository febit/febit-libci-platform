/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitea;

import org.febit.lang.protocol.IResponse;
import org.febit.lang.protocol.Page;
import org.febit.lang.protocol.Pagination;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.service.annotation.DeleteExchange;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;
import org.springframework.web.service.annotation.PatchExchange;
import org.springframework.web.service.annotation.PostExchange;

import org.febit.libci.platform.clients.gitea.model.GiteaHook;
import org.febit.libci.platform.clients.gitea.model.GiteaHookCreateForm;
import org.febit.libci.platform.clients.gitea.model.GiteaHookEditForm;

@HttpExchange(
        value = GiteaApi.REPOS,
        accept = GiteaApi.ACCEPT_JSON
)
public interface GiteaWebhookApi {

    @GetExchange(url = "/{owner}/{repo}/hooks")
    IResponse<Page<GiteaHook>> list(GiteaSubject.WithRepo repo, Pagination pagination);

    @PostExchange(url = "/{owner}/{repo}/hooks")
    IResponse<GiteaHook> create(GiteaSubject.WithRepo repo, @RequestBody GiteaHookCreateForm body);

    @PatchExchange(url = "/{owner}/{repo}/hooks/{id}")
    IResponse<GiteaHook> patch(
            GiteaSubject.WithRepo repo,
            @PathVariable("id") long id,
            @RequestBody GiteaHookEditForm body
    );

    @GetExchange(url = "/{owner}/{repo}/hooks/{id}")
    IResponse<GiteaHook> get(GiteaSubject.WithRepo repo, @PathVariable("id") long id);

    @DeleteExchange(url = "/{owner}/{repo}/hooks/{id}")
    IResponse<Void> delete(GiteaSubject.WithRepo repo, @PathVariable("id") long id);
}
