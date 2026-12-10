/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.gitlab.api;

import org.febit.lang.protocol.IBasicApi;
import org.febit.lang.protocol.IResponse;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

import org.febit.libci.platform.common.auth.Permissions;
import org.febit.libci.platform.common.domain.access.ProjectAccess;
import org.febit.libci.platform.common.security.SecretString;
import org.febit.libci.platform.common.validation.EcmaSafeId;
import org.febit.libci.platform.common.web.JsonApiMapping;
import org.febit.libci.platform.console.assembler.GitRepoAssembler;
import org.febit.libci.platform.console.auth.ProjectAuthing;
import org.febit.libci.platform.console.gitlab.service.GitLabRemoteAccessGuard;
import org.febit.libci.platform.console.model.git.GitRepoCreateForm;
import org.febit.libci.platform.console.model.git.GitRepoVO;
import org.febit.libci.platform.console.repository.GitRepoRepo;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@Tag(name = "GitLab / Git Repo")
@Validated
@lombok.RequiredArgsConstructor
@JsonApiMapping("/api/v1/projects/{projectId}/gitlab")
public class GitLabGitRepoApi implements IBasicApi {

    private final ProjectAuthing authing;
    private final GitRepoRepo repo;
    private final GitRepoAssembler repoAssembler;
    private final GitLabRemoteAccessGuard accessGuard;

    @Permissions.BasicUser
    @Operation(description = "Links an existing GitLab project to the repo after verifying Maintainer access.")
    @PostMapping("/git-repos/link")
    @ApiResponse(responseCode = "403", description = "Access denied")
    public IResponse<GitRepoVO> link(
            @EcmaSafeId @PathVariable Long projectId,
            @RequestHeader(GitLabApiHeaders.HEADER_DELEGATE_TOKEN) SecretString gitLabToken,
            @RequestBody @Valid GitRepoCreateForm form
    ) {
        authing.project().ensure(ProjectAccess.MANAGE_SETTINGS, projectId);
        accessGuard.requireMaintainer(form.getInstanceId(), gitLabToken, form.getPath());
        return ok(repoAssembler.vo(repo.create(projectId, form)));
    }
}
