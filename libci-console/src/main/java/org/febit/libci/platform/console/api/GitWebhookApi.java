/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.api;

import org.febit.lang.protocol.IBasicApi;
import org.febit.lang.protocol.IResponse;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

import org.febit.libci.platform.common.auth.Permissions;
import org.febit.libci.platform.common.domain.access.GitRepoAccess;
import org.febit.libci.platform.common.validation.EcmaSafeId;
import org.febit.libci.platform.common.web.JsonApiMapping;
import org.febit.libci.platform.console.assembler.GitEventLogAssembler;
import org.febit.libci.platform.console.assembler.GitWebhookAssembler;
import org.febit.libci.platform.console.auth.ProjectAuthing;
import org.febit.libci.platform.console.model.KeysetPage;
import org.febit.libci.platform.console.model.git.GitEventLogFilter;
import org.febit.libci.platform.console.model.git.GitEventLogVO;
import org.febit.libci.platform.console.model.git.GitWebhookConfigVO;
import org.febit.libci.platform.console.model.git.GitWebhookTokenVO;
import org.febit.libci.platform.console.model.git.GitWebhookUpdateForm;
import org.febit.libci.platform.console.model.git.GitWebhookVO;
import org.febit.libci.platform.console.repository.GitEventLogRepo;
import org.febit.libci.platform.console.repository.GitWebhookRepo;
import org.febit.libci.platform.console.util.PageUtils;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import java.util.UUID;

@Tag(name = "Git Webhooks")
@JsonApiMapping({
        "/api/v1/git-webhooks"
})
@lombok.RequiredArgsConstructor
public class GitWebhookApi implements IBasicApi {

    private final ProjectAuthing authing;

    private final GitWebhookRepo repo;
    private final GitWebhookAssembler assembler;
    private final GitEventLogRepo eventLogRepo;
    private final GitEventLogAssembler eventLogAssembler;

    @Permissions.BasicUser
    @Operation(description = "Returns git repo webhook.")
    @GetMapping("/{webhookId}")
    public IResponse<GitWebhookVO> getById(@EcmaSafeId @PathVariable Long webhookId) {
        authing.webhooks().ensure(GitRepoAccess.MANAGE_INTEGRATION, webhookId);
        return ok(assembler.vo(
            repo.require(webhookId)
        ));
    }

    @Permissions.BasicUser
    @Operation(description = "Returns git repo event logs.")
    @PostMapping("/{webhookId}/events/search")
    public IResponse<KeysetPage<GitEventLogVO, UUID>> events(
            @EcmaSafeId @PathVariable Long webhookId,
            @RequestParam(defaultValue = "50") int size,
            @RequestBody @Valid GitEventLogFilter form
    ) {
        authing.webhooks().ensure(GitRepoAccess.MANAGE_INTEGRATION, webhookId);
        form.setWebhookId(webhookId);
        return ok(eventLogAssembler.vo(
            eventLogRepo.search(PageUtils.clampSize(size), form)
        ));
    }

    @Permissions.BasicUser
    @Operation(description = "Returns git repo webhook token.")
    @GetMapping("/{webhookId}/token")
    public IResponse<GitWebhookTokenVO> token(@EcmaSafeId @PathVariable Long webhookId) {
        authing.webhooks().ensure(GitRepoAccess.MANAGE_INTEGRATION, webhookId);
        return ok(assembler.tokenVO(repo.tokenOf(webhookId)));
    }

    @Permissions.BasicUser
    @Operation(description = "Updates git repo webhook.")
    @PutMapping("/{webhookId}")
    public IResponse<GitWebhookConfigVO> update(
            @EcmaSafeId @PathVariable Long webhookId,
            @RequestBody @Valid GitWebhookUpdateForm form
    ) {
        authing.webhooks().ensure(GitRepoAccess.MANAGE_INTEGRATION, webhookId);
        repo.update(webhookId, form);
        return ok(
                assembler.configVO(repo.require(webhookId))
        );
    }

    @Permissions.BasicUser
    @Operation(description = "Enables git repo webhook.")
    @PostMapping("/{webhookId}/enable")
    public IResponse<Void> enable(@EcmaSafeId @PathVariable Long webhookId) {
        authing.webhooks().ensure(GitRepoAccess.MANAGE_INTEGRATION, webhookId);
        repo.enable(webhookId);
        return ok();
    }

    @Permissions.BasicUser
    @Operation(description = "Disables git repo webhook.")
    @PostMapping("/{webhookId}/disable")
    public IResponse<Void> disable(@EcmaSafeId @PathVariable Long webhookId) {
        authing.webhooks().ensure(GitRepoAccess.MANAGE_INTEGRATION, webhookId);
        repo.disable(webhookId);
        return ok();
    }

    @Permissions.BasicUser
    @Operation(description = "Rotates the webhook secret; the previous token stops validating immediately.")
    @PostMapping("/{webhookId}/token/rotate")
    public IResponse<GitWebhookTokenVO> rotateToken(@EcmaSafeId @PathVariable Long webhookId) {
        authing.webhooks().ensure(GitRepoAccess.MANAGE_INTEGRATION, webhookId);
        return ok(assembler.tokenVO(repo.rotateToken(webhookId)));
    }

    @Permissions.BasicUser
    @Operation(description = "Soft-deletes the git repo webhook and revokes its scoped credentials.")
    @DeleteMapping("/{webhookId}")
    public IResponse<Void> deleteById(@EcmaSafeId @PathVariable Long webhookId) {
        authing.webhooks().ensure(GitRepoAccess.MANAGE_INTEGRATION, webhookId);
        repo.delete(webhookId);
        return ok();
    }
}
