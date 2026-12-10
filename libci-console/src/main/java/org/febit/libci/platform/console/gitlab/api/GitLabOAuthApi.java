/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.gitlab.api;

import org.febit.lang.protocol.IBasicApi;
import org.febit.lang.protocol.IResponse;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

import org.febit.libci.platform.common.auth.Permissions;
import org.febit.libci.platform.common.web.JsonApiMapping;
import org.febit.libci.platform.console.gitlab.model.GitLabOAuthAuthorizeVO;
import org.febit.libci.platform.console.gitlab.model.GitLabOAuthTokenExchangeForm;
import org.febit.libci.platform.console.gitlab.model.GitLabOAuthTokenVO;
import org.febit.libci.platform.console.gitlab.service.GitLabOAuthTokenService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.jspecify.annotations.Nullable;

@Tag(name = "GitLab / OAuth")
@Validated
@lombok.RequiredArgsConstructor
@JsonApiMapping("/api/v1/gitlab")
public class GitLabOAuthApi implements IBasicApi {

    private final GitLabOAuthTokenService service;

    @Permissions.BasicUser
    @Operation(description = "Builds the GitLab OAuth authorization URL.")
    @GetMapping("/instances/{gitInstanceId}/oauth/authorize")
    public IResponse<GitLabOAuthAuthorizeVO> authorize(
            @PathVariable Long gitInstanceId,
            @RequestParam(name = "codeChallenge", required = false) @Nullable String codeChallenge
    ) {
        return ok(service.authorize(gitInstanceId, codeChallenge));
    }

    @Permissions.BasicUser
    @Operation(description = "Exchanges GitLab oauth code for token.")
    @PostMapping("/instances/{gitInstanceId}/oauth/token")
    public IResponse<GitLabOAuthTokenVO> exchangeToken(
            @PathVariable Long gitInstanceId,
            @RequestBody @Valid GitLabOAuthTokenExchangeForm form
    ) {
        return ok(service.exchange(gitInstanceId, form));
    }
}
