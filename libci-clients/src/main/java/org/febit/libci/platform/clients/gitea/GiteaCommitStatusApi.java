/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitea;

import org.febit.lang.protocol.IResponse;
import org.febit.lang.protocol.Pagination;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;
import org.springframework.web.service.annotation.PostExchange;

import org.febit.libci.platform.clients.gitea.model.GiteaCombinedStatus;
import org.febit.libci.platform.clients.gitea.model.GiteaCommitStatus;
import org.febit.libci.platform.clients.gitea.model.GiteaStatusCreateForm;

@HttpExchange(
        value = GiteaApi.REPOS,
        accept = GiteaApi.ACCEPT_JSON
)
public interface GiteaCommitStatusApi {

    @PostExchange(url = "/{owner}/{repo}/statuses/{sha}")
    IResponse<GiteaCommitStatus> create(
            GiteaSubject.WithRepo repo,
            @PathVariable("sha") String sha,
            @RequestBody GiteaStatusCreateForm body
    );

    @GetExchange(url = "/{owner}/{repo}/commits/{ref}/status")
    IResponse<GiteaCombinedStatus> getCombined(
            GiteaSubject.WithRepo repo,
            @PathVariable("ref") String ref,
            Pagination pagination
    );
}
