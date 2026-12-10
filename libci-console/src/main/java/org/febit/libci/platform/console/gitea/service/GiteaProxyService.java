/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.gitea.service;

import org.febit.lang.protocol.Page;
import org.febit.lang.protocol.Pagination;
import org.springframework.stereotype.Service;

import org.febit.libci.platform.clients.gitea.GiteaRepoApi;
import org.febit.libci.platform.clients.gitea.model.GiteaBaseSubject;
import org.febit.libci.platform.clients.gitea.model.GiteaRepoFilter;
import org.febit.libci.platform.clients.gitea.model.GiteaRepository;
import org.febit.libci.platform.common.security.SecretString;
import org.febit.libci.platform.console.gitea.model.GiteaRepoSearchForm;
import org.febit.libci.platform.console.service.GitInstanceCache;
import org.febit.libci.platform.console.util.GiteaErrors;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.util.List;

import static org.febit.lang.util.Defaults.nvl;

@Service
@RequiredArgsConstructor
@Slf4j
public class GiteaProxyService {

    private final GiteaRepoApi repoApi;
    private final GitInstanceCache cache;

    public Page<GiteaRepository> searchRepositories(
            SecretString giteaToken,
            Long gitInstanceId,
            Pagination page,
            GiteaRepoSearchForm form
    ) {
        var filter = GiteaRepoFilter.builder()
                .q(form.getQ())
                .build();
        log.debug("[Gitea] searchRepositories instance={}", gitInstanceId);
        var subject = GiteaBaseSubject.builder()
                .baseUrl(cache.apiBaseUrl(gitInstanceId))
                .accessToken(giteaToken)
                .build();
        var response = repoApi.search(subject, page, filter);
        GiteaErrors.ofDelegate(response.getStatus()).failedFrom(response, "search repositories");
        var result = response.getData();
        var data = result.data();
        List<GiteaRepository> rows = nvl(data, List.of());
        var count = result.count();
        var total = nvl(count, (long) rows.size());
        return Page.of(page, total, rows);
    }

}
