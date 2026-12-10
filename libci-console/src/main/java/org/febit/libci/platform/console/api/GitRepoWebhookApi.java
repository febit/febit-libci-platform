/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.api;

import org.febit.lang.protocol.IBasicApi;
import org.febit.lang.protocol.IResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import org.febit.libci.platform.common.auth.Permissions;
import org.febit.libci.platform.common.domain.access.GitRepoAccess;
import org.febit.libci.platform.common.validation.EcmaSafeId;
import org.febit.libci.platform.common.web.JsonApiMapping;
import org.febit.libci.platform.console.assembler.GitWebhookAssembler;
import org.febit.libci.platform.console.auth.ProjectAuthing;
import org.febit.libci.platform.console.model.git.GitWebhookCreateForm;
import org.febit.libci.platform.console.model.git.GitWebhookFilter;
import org.febit.libci.platform.console.model.git.GitWebhookPreviewForm;
import org.febit.libci.platform.console.model.git.GitWebhookPreviewVO;
import org.febit.libci.platform.console.model.git.GitWebhookVO;
import org.febit.libci.platform.console.repository.GitRepoRepo;
import org.febit.libci.platform.console.repository.GitWebhookRepo;
import org.febit.libci.platform.console.service.GitWebhookService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import java.util.List;

@Tag(name = "Git Repo Webhooks")
@JsonApiMapping({
        "/api/v1/git-repos/{repoId}/webhooks"
})
@lombok.RequiredArgsConstructor
public class GitRepoWebhookApi implements IBasicApi {

    private final ProjectAuthing authing;

    private final GitWebhookAssembler assembler;

    private final GitRepoRepo gitRepoRepo;
    private final GitWebhookRepo repo;
    private final GitWebhookService service;

    @Permissions.BasicUser
    @Operation(description = "Creates git repo scoped webhook.")
    @PostMapping
    @ApiResponse(responseCode = "404", description = "Git repository not found")
    public IResponse<GitWebhookVO> create(
            @EcmaSafeId @PathVariable Long repoId,
            @RequestBody @Valid GitWebhookCreateForm form
    ) {
        authing.gitRepos().ensure(GitRepoAccess.MANAGE_INTEGRATION, repoId);
        return ok(assembler.vo(
            repo.create(repoId, form)
        ));
    }

    @Permissions.BasicUser
    @Operation(description = "Returns git repo scoped webhook preview.")
    @PostMapping("/preview")
    @ApiResponse(responseCode = "404", description = "Git repository not found")
    public IResponse<GitWebhookPreviewVO> preview(
            @EcmaSafeId @PathVariable Long repoId,
            @RequestBody @Valid GitWebhookPreviewForm form
    ) {
        authing.gitRepos().ensure(GitRepoAccess.MANAGE_INTEGRATION, repoId);
        return ok(service.preview(repoId, form));
    }

    @Permissions.BasicUser
    @Operation(description = "Lists git repo scoped webhook.")
    @PostMapping("/list")
    public IResponse<List<GitWebhookVO>> list(
            @EcmaSafeId @PathVariable Long repoId,
            @RequestBody @Valid GitWebhookFilter filter
    ) {
        authing.gitRepos().ensure(GitRepoAccess.MANAGE_INTEGRATION, repoId);
        gitRepoRepo.require(repoId);
        filter.setRepoId(repoId);
        return ok(assembler.vo(
            repo.list(filter)
        ));
    }
}
