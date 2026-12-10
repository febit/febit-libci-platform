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
import org.febit.libci.platform.console.auth.ProjectAuthing;
import org.febit.libci.platform.console.gitlab.model.GitLabWebhookTargetForm;
import org.febit.libci.platform.console.gitlab.model.GitLabWebhookVO;
import org.febit.libci.platform.console.gitlab.service.GitLabRemoteAccessGuard;
import org.febit.libci.platform.console.gitlab.service.GitLabWebhookService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import java.util.List;

@Tag(name = "GitLab / Webhook")
@Validated
@lombok.RequiredArgsConstructor
@JsonApiMapping("/api/v1/projects/{projectId}/gitlab")
public class GitLabWebhookApi implements IBasicApi {

    private final ProjectAuthing authing;
    private final GitLabWebhookService service;
    private final GitLabRemoteAccessGuard accessGuard;

    @Permissions.BasicUser
    @Operation(description = "Inspects remote GitLab webhooks.")
    @PostMapping("/webhooks/inspect")
    public IResponse<List<GitLabWebhookVO>> inspect(
            @EcmaSafeId @PathVariable Long projectId,
            @RequestHeader(GitLabApiHeaders.HEADER_DELEGATE_TOKEN) SecretString gitLabToken,
            @RequestBody @Valid GitLabWebhookTargetForm form
    ) {
        authing.project().ensure(ProjectAccess.MANAGE_SETTINGS, projectId);
        accessGuard.requireMaintainer(form.getGitInstanceId(), gitLabToken, form.getProject());
        return ok(service.inspect(gitLabToken, projectId, form));
    }

    @Permissions.BasicUser
    @Operation(description = "Reconciles GitLab webhook.")
    @PostMapping("/webhooks/reconcile")
    public IResponse<Void> reconcile(
            @EcmaSafeId @PathVariable Long projectId,
            @RequestHeader(GitLabApiHeaders.HEADER_DELEGATE_TOKEN) SecretString gitLabToken,
            @RequestBody @Valid GitLabWebhookTargetForm form
    ) {
        authing.project().ensure(ProjectAccess.MANAGE_SETTINGS, projectId);
        accessGuard.requireMaintainer(form.getGitInstanceId(), gitLabToken, form.getProject());
        service.reconcile(projectId, gitLabToken, form);
        return ok();
    }
}
