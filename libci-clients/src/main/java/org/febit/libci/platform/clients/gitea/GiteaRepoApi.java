/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitea;

import org.febit.common.rest.client.service.annotation.RequestParamForm;
import org.febit.lang.protocol.IResponse;
import org.febit.lang.protocol.Pagination;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.service.annotation.DeleteExchange;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;
import org.springframework.web.service.annotation.PutExchange;

import org.febit.libci.platform.clients.gitea.model.GiteaCollaboratorForm;
import org.febit.libci.platform.clients.gitea.model.GiteaRepoFilter;
import org.febit.libci.platform.clients.gitea.model.GiteaRepository;
import org.febit.libci.platform.clients.gitea.model.GiteaRepositorySearchResult;

@HttpExchange(
        value = GiteaApi.REPOS,
        accept = GiteaApi.ACCEPT_JSON
)
public interface GiteaRepoApi {

    @GetExchange(url = "/{owner}/{repo}")
    IResponse<GiteaRepository> get(GiteaSubject.WithRepo repo);

    @GetExchange(url = "/search")
    IResponse<GiteaRepositorySearchResult> search(
            GiteaSubject subject,
            Pagination pagination,
            @RequestParamForm GiteaRepoFilter filter
    );

    /**
     * Requires repo admin privilege.
     */
    @PutExchange(url = "/{owner}/{repo}/collaborators/{collaborator}")
    IResponse<Void> addCollaborator(
            GiteaSubject.WithRepo repo,
            @PathVariable("collaborator") String collaborator,
            @RequestBody GiteaCollaboratorForm body
    );

    /**
     * Not idempotent: Gitea returns 404 when the target is not a collaborator.
     */
    @DeleteExchange(url = "/{owner}/{repo}/collaborators/{collaborator}")
    IResponse<Void> removeCollaborator(
            GiteaSubject.WithRepo repo,
            @PathVariable("collaborator") String collaborator
    );
}
