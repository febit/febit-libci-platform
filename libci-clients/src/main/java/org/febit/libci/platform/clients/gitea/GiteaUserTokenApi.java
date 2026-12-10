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
import org.springframework.web.service.annotation.PostExchange;

import org.febit.libci.platform.clients.gitea.model.GiteaAccessToken;
import org.febit.libci.platform.clients.gitea.model.GiteaUserTokenCreateForm;

@HttpExchange(
        value = GiteaApi.USERS,
        accept = GiteaApi.ACCEPT_JSON
)
public interface GiteaUserTokenApi {

    @GetExchange(url = "/{username}/tokens")
    IResponse<Page<GiteaAccessToken>> list(
            GiteaSubject subject,
            @PathVariable("username") String username,
            Pagination pagination
    );

    @PostExchange(url = "/{username}/tokens")
    IResponse<GiteaAccessToken> create(
            GiteaSubject subject,
            @PathVariable("username") String username,
            @RequestBody GiteaUserTokenCreateForm body
    );

    @DeleteExchange(url = "/{username}/tokens/{token}")
    IResponse<Void> delete(
            GiteaSubject subject,
            @PathVariable("username") String username,
            @PathVariable("token") String token
    );
}
