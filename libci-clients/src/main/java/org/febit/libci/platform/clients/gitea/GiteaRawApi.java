/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitea;

import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;

import org.febit.libci.platform.clients.gitea.config.SubPath;

@HttpExchange(value = GiteaApi.REPOS)
public interface GiteaRawApi {

    @GetExchange(url = "/{owner}/{repo}/raw", accept = "*/*")
    byte[] get(
            GiteaSubject.WithRepo repo,
            @SubPath String filepath,
            @RequestParam(name = "ref", required = false) String ref
    );
}
