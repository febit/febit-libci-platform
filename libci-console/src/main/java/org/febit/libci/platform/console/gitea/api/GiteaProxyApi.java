/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.gitea.api;

import org.febit.lang.protocol.IBasicApi;
import org.febit.lang.protocol.IResponse;
import org.febit.lang.protocol.Page;
import org.febit.lang.protocol.Pagination;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

import org.febit.libci.platform.clients.gitea.model.GiteaRepository;
import org.febit.libci.platform.common.auth.Permissions;
import org.febit.libci.platform.common.security.SecretString;
import org.febit.libci.platform.common.web.JsonApiMapping;
import org.febit.libci.platform.console.gitea.model.GiteaRepoSearchForm;
import org.febit.libci.platform.console.gitea.service.GiteaProxyService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;


@Tag(name = "Gitea / Proxy")
@Validated
@lombok.RequiredArgsConstructor
@JsonApiMapping("/api/v1/gitea")
public class GiteaProxyApi implements IBasicApi {

    private final GiteaProxyService service;

    @Permissions.BasicUser
    @Operation(description = "Searches gitea proxy repositories.")
    @PostMapping("/instances/{gitInstanceId}/repos/search")
    public IResponse<Page<GiteaRepository>> searchRepositories(
            @PathVariable Long gitInstanceId,
            Pagination page,
            @RequestHeader(GiteaApiHeaders.HEADER_DELEGATE_TOKEN) SecretString giteaToken,
            @RequestBody @Valid GiteaRepoSearchForm form
    ) {
        return ok(service.searchRepositories(giteaToken, gitInstanceId, page, form));
    }

}
