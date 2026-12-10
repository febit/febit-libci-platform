/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.gitlab.api;

import org.febit.lang.protocol.IBasicApi;
import org.febit.lang.protocol.IResponse;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

import org.febit.libci.platform.common.auth.Permissions;
import org.febit.libci.platform.common.domain.access.ProjectAccess;
import org.febit.libci.platform.common.security.SecretString;
import org.febit.libci.platform.common.validation.EcmaSafeId;
import org.febit.libci.platform.common.web.JsonApiMapping;
import org.febit.libci.platform.console.auth.ProjectAuthing;
import org.febit.libci.platform.console.gitlab.model.GitLabBotRepoForm;
import org.febit.libci.platform.console.gitlab.model.GitLabBotVO;
import org.febit.libci.platform.console.gitlab.service.GitLabBotService;
import org.febit.libci.platform.console.gitlab.service.GitLabRemoteAccessGuard;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@Tag(name = "GitLab / Bot")
@Validated
@lombok.RequiredArgsConstructor
@JsonApiMapping("/api/v1/projects/{projectId}/gitlab/bots")
public class GitLabBotApi implements IBasicApi {

    private final ProjectAuthing authing;
    private final GitLabBotService service;
    private final GitLabRemoteAccessGuard accessGuard;

    @Permissions.BasicUser
    @Operation(description = "Issues a GitLab project access token, revoking stale platform tokens.")
    @PostMapping("/token/issue")
    @ApiResponse(responseCode = "403", description = "Access denied")
    public IResponse<GitLabBotVO> issue(
            @EcmaSafeId @PathVariable Long projectId,
            @RequestHeader(GitLabApiHeaders.HEADER_DELEGATE_TOKEN) SecretString gitLabToken,
            @RequestBody @Valid GitLabBotRepoForm form
    ) {
        authing.project().ensure(ProjectAccess.MANAGE_SETTINGS, projectId);
        accessGuard.requireMaintainer(form.getGitInstanceId(), gitLabToken, form.getProjectPath());
        return ok(service.issue(projectId, gitLabToken, form));
    }

    @Permissions.BasicUser
    @Operation(description = "Revokes the GitLab project access token bound to this project and repository.")
    @DeleteMapping("/token")
    @ApiResponse(responseCode = "403", description = "Access denied")
    public IResponse<Void> revoke(
            @EcmaSafeId @PathVariable Long projectId,
            @RequestHeader(GitLabApiHeaders.HEADER_DELEGATE_TOKEN) SecretString gitLabToken,
            @Valid @ModelAttribute GitLabBotRepoForm form
    ) {
        authing.project().ensure(ProjectAccess.MANAGE_SETTINGS, projectId);
        accessGuard.requireMaintainer(form.getGitInstanceId(), gitLabToken, form.getProjectPath());
        service.revoke(gitLabToken, form);
        return ok();
    }
}
