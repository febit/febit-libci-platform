/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.gitea.api;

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
import org.febit.libci.platform.console.gitea.model.GiteaBotInstanceForm;
import org.febit.libci.platform.console.gitea.model.GiteaBotRepoForm;
import org.febit.libci.platform.console.gitea.model.GiteaBotVO;
import org.febit.libci.platform.console.gitea.service.GiteaBotService;
import org.febit.libci.platform.console.gitea.service.GiteaRemoteAccessGuard;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@Tag(name = "Gitea / Bot")
@Validated
@lombok.RequiredArgsConstructor
@JsonApiMapping("/api/v1/projects/{projectId}/gitea/bots")
public class GiteaBotApi implements IBasicApi {

    private final ProjectAuthing authing;
    private final GiteaBotService service;
    private final GiteaRemoteAccessGuard accessGuard;

    @Permissions.BasicUser
    @Operation(description = "Issues a Gitea bot access token.")
    @PostMapping("/token/issue")
    @ApiResponse(responseCode = "403", description = "Access denied")
    public IResponse<GiteaBotVO> issue(
            @EcmaSafeId @PathVariable Long projectId,
            @RequestBody @Valid GiteaBotInstanceForm form
    ) {
        authing.project().ensure(ProjectAccess.MANAGE_SETTINGS, projectId);
        return ok(service.issue(projectId, form));
    }

    @Permissions.BasicUser
    @Operation(description = "Adds the Gitea bot as a read collaborator.")
    @PostMapping("/collaborator")
    public IResponse<Void> add(
            @EcmaSafeId @PathVariable Long projectId,
            @RequestHeader(GiteaApiHeaders.HEADER_DELEGATE_TOKEN) SecretString giteaToken,
            @RequestBody @Valid GiteaBotRepoForm form
    ) {
        authing.project().ensure(ProjectAccess.MANAGE_SETTINGS, projectId);
        accessGuard.requireMaintainer(form.getGitInstanceId(), giteaToken, form.repoPath());
        service.add(projectId, giteaToken, form);
        return ok();
    }

    @Permissions.BasicUser
    @Operation(description = "Removes the Gitea bot read collaborator.")
    @DeleteMapping("/collaborator")
    public IResponse<Void> remove(
            @EcmaSafeId @PathVariable Long projectId,
            @RequestHeader(GiteaApiHeaders.HEADER_DELEGATE_TOKEN) SecretString giteaToken,
            @Valid @ModelAttribute GiteaBotRepoForm form
    ) {
        authing.project().ensure(ProjectAccess.MANAGE_SETTINGS, projectId);
        accessGuard.requireMaintainer(form.getGitInstanceId(), giteaToken, form.repoPath());
        service.remove(projectId, giteaToken, form);
        return ok();
    }

    @Permissions.BasicUser
    @Operation(description = "Revokes the Gitea bot access token.")
    @DeleteMapping("/token")
    public IResponse<Void> revoke(
            @EcmaSafeId @PathVariable Long projectId,
            @Valid @ModelAttribute GiteaBotInstanceForm form
    ) {
        authing.project().ensure(ProjectAccess.MANAGE_SETTINGS, projectId);
        service.revoke(projectId, form.getGitInstanceId());
        return ok();
    }
}
