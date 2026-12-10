/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.gitea.api;

import org.febit.lang.protocol.IBasicApi;
import org.febit.lang.protocol.IResponse;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import org.febit.libci.platform.common.auth.Permissions;
import org.febit.libci.platform.common.web.JsonApiMapping;
import org.febit.libci.platform.console.gitea.model.GiteaOAuthAuthorizeVO;
import org.febit.libci.platform.console.gitea.model.GiteaOAuthTokenExchangeForm;
import org.febit.libci.platform.console.gitea.model.GiteaOAuthTokenVO;
import org.febit.libci.platform.console.gitea.service.GiteaOAuthTokenService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;


@Tag(name = "Gitea / OAuth")
@Validated
@lombok.RequiredArgsConstructor
@JsonApiMapping("/api/v1/gitea")
public class GiteaOAuthApi implements IBasicApi {

    private final GiteaOAuthTokenService service;

    @Permissions.BasicUser
    @Operation(description = "Builds the Gitea OAuth authorization URL.")
    @GetMapping("/instances/{gitInstanceId}/oauth/authorize")
    public IResponse<GiteaOAuthAuthorizeVO> authorize(
            @PathVariable Long gitInstanceId
    ) {
        return ok(service.authorize(gitInstanceId));
    }

    @Permissions.BasicUser
    @Operation(description = "Exchanges the Gitea OAuth code for a token.")
    @PostMapping("/instances/{gitInstanceId}/oauth/token")
    public IResponse<GiteaOAuthTokenVO> exchangeToken(
            @PathVariable Long gitInstanceId,
            @RequestBody @Valid GiteaOAuthTokenExchangeForm form
    ) {
        return ok(service.exchange(gitInstanceId, form));
    }
}
