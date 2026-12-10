/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitea;

import org.febit.lang.protocol.IResponse;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;

import org.febit.libci.platform.clients.gitea.model.GiteaUser;

@HttpExchange(
        value = GiteaApi.USER,
        accept = GiteaApi.ACCEPT_JSON
)
public interface GiteaUserApi {

    @GetExchange
    IResponse<GiteaUser> get(GiteaSubject subject);
}
