/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.gitlab.api;

import org.febit.lang.protocol.IBasicApi;
import org.febit.lang.protocol.IResponse;
import org.febit.lang.protocol.Page;
import org.febit.lang.protocol.Pagination;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

import org.febit.libci.platform.clients.gitlab.model.GitLabProject;
import org.febit.libci.platform.common.auth.Permissions;
import org.febit.libci.platform.common.security.SecretString;
import org.febit.libci.platform.common.web.JsonApiMapping;
import org.febit.libci.platform.console.gitlab.model.GitLabRepoSearchForm;
import org.febit.libci.platform.console.gitlab.service.GitLabProxyService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@Tag(name = "GitLab / Proxy")
@Validated
@lombok.RequiredArgsConstructor
@JsonApiMapping("/api/v1/gitlab")
public class GitLabProxyApi implements IBasicApi {

    private final GitLabProxyService service;

    @Permissions.BasicUser
    @Operation(description = "Searches GitLab proxy repositories.")
    @PostMapping("/instances/{gitInstanceId}/repos/search")
    public IResponse<Page<GitLabProject>> searchRepositories(
            @PathVariable Long gitInstanceId,
            Pagination page,
            @RequestHeader(GitLabApiHeaders.HEADER_DELEGATE_TOKEN) SecretString gitLabToken,
            @RequestBody @Valid GitLabRepoSearchForm form
    ) {
        return ok(service.searchRepositories(gitLabToken, gitInstanceId, page, form));
    }
}
