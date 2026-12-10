/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitea;

import org.febit.lang.protocol.IResponse;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;

import org.febit.libci.platform.clients.gitea.config.SubPath;
import org.febit.libci.platform.clients.gitea.model.GiteaContent;

@HttpExchange(
        value = GiteaApi.REPOS,
        accept = GiteaApi.ACCEPT_JSON
)
public interface GiteaContentApi {

    @GetExchange(url = "/{owner}/{repo}/contents")
    IResponse<GiteaContent> get(
            GiteaSubject.WithRepo repo,
            @SubPath String filepath,
            @RequestParam(name = "ref", required = false) String ref
    );
}
