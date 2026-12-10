/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.gitea.api;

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
import org.febit.libci.platform.console.auth.ProjectAuthing;
import org.febit.libci.platform.console.gitea.model.GiteaWebhookTargetForm;
import org.febit.libci.platform.console.gitea.model.GiteaWebhookVO;
import org.febit.libci.platform.console.gitea.service.GiteaRemoteAccessGuard;
import org.febit.libci.platform.console.gitea.service.GiteaWebhookService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import java.util.List;

@Tag(name = "Gitea / Webhook")
@Validated
@lombok.RequiredArgsConstructor
@JsonApiMapping("/api/v1/projects/{projectId}/gitea")
public class GiteaWebhookApi implements IBasicApi {

    private final ProjectAuthing authing;
    private final GiteaWebhookService service;
    private final GiteaRemoteAccessGuard accessGuard;

    @Permissions.BasicUser
    @Operation(description = "Inspects remote Gitea webhooks.")
    @PostMapping("/webhooks/inspect")
    public IResponse<List<GiteaWebhookVO>> inspect(
            @EcmaSafeId @PathVariable Long projectId,
            @RequestHeader(GiteaApiHeaders.HEADER_DELEGATE_TOKEN) SecretString giteaToken,
            @RequestBody @Valid GiteaWebhookTargetForm form
    ) {
        authing.project().ensure(ProjectAccess.MANAGE_SETTINGS, projectId);
        accessGuard.requireMaintainer(form.getGitInstanceId(), giteaToken, form.repoPath());
        return ok(service.inspect(giteaToken, projectId, form));
    }

    @Permissions.BasicUser
    @Operation(description = "Reconciles gitea webhook.")
    @PostMapping("/webhooks/reconcile")
    public IResponse<Void> reconcile(
            @EcmaSafeId @PathVariable Long projectId,
            @RequestHeader(GiteaApiHeaders.HEADER_DELEGATE_TOKEN) SecretString giteaToken,
            @RequestBody @Valid GiteaWebhookTargetForm form
    ) {
        authing.project().ensure(ProjectAccess.MANAGE_SETTINGS, projectId);
        accessGuard.requireMaintainer(form.getGitInstanceId(), giteaToken, form.repoPath());
        service.reconcile(projectId, giteaToken, form);
        return ok();
    }
}
