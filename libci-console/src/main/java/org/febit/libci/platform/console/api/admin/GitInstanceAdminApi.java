/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.api.admin;

import org.febit.lang.protocol.IBasicApi;
import org.febit.lang.protocol.IResponse;
import org.febit.lang.protocol.Page;
import org.febit.lang.protocol.Pagination;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;

import org.febit.libci.platform.common.auth.Permissions;
import org.febit.libci.platform.common.validation.EcmaSafeId;
import org.febit.libci.platform.common.web.JsonApiMapping;
import org.febit.libci.platform.console.assembler.GitInstanceAssembler;
import org.febit.libci.platform.console.model.git.*;
import org.febit.libci.platform.console.repository.GitInstanceRepo;
import org.febit.libci.platform.console.service.GitInstanceCache;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;


@Tag(name = "Admin / Git Instances")
@Validated
@lombok.RequiredArgsConstructor
@JsonApiMapping("/api/v1/admin/git-instances")
public class GitInstanceAdminApi implements IBasicApi {

    private final GitInstanceRepo repo;
    private final GitInstanceCache gitInstanceCache;
    private final GitInstanceAssembler assembler;

    @Permissions.Admin
    @Permissions.Maintenance
    @Operation(description = "Returns a git instance by id.")
    @GetMapping("/{id}")
    public IResponse<GitInstanceAdminVO> getById(
            @EcmaSafeId @PathVariable Long id
    ) {
        return ok(assembler.adminVO(
                repo.require(id)
        ));
    }

    @Permissions.Admin
    @Permissions.Maintenance
    @Operation(description = "Searches git instances.")
    @PostMapping("/search")
    public IResponse<Page<GitInstanceAdminVO>> search(
            Pagination page,
            @RequestBody @Valid GitInstanceAdminFilter form
    ) {
        return ok(
                assembler.adminVO(repo.search(page, form))
        );
    }

    @Permissions.Admin
    @Permissions.Maintenance
    @Operation(description = "Creates a git instance.")
    @PostMapping
    public IResponse<GitInstanceAdminVO> create(
            @RequestBody @Valid GitInstanceCreateForm form
    ) {
        return ok(assembler.adminVO(
                repo.create(form)
        ));
    }

    @Permissions.Admin
    @Permissions.Maintenance
    @Operation(description = "Updates a git instance.")
    @PutMapping("/{id}")
    public IResponse<GitInstanceAdminVO> update(
            @EcmaSafeId @PathVariable Long id,
            @RequestBody @Valid GitInstanceUpdateForm form
    ) {
        repo.update(id, form);
        gitInstanceCache.evict(id);
        return ok(assembler.adminVO(
                repo.require(id)
        ));
    }

    @Permissions.Admin
    @Permissions.Maintenance
    @Operation(description = "Sets or replaces the Gitea admin credential; rejected for other providers.")
    @PutMapping("/{id}/admin-credential")
    public IResponse<GitInstanceAdminVO> setAdminCredential(
            @EcmaSafeId @PathVariable Long id,
            @RequestBody @Valid GitInstanceAdminInput input
    ) {
        repo.setAdminCredential(id, input);
        return ok(assembler.adminVO(
            repo.require(id)
        ));
    }

    @Permissions.Admin
    @Permissions.Maintenance
    @Operation(description = "Clears the admin credential.")
    @DeleteMapping("/{id}/admin-credential")
    public IResponse<Void> clearAdminCredential(@EcmaSafeId @PathVariable Long id) {
        repo.clearAdminCredential(id);
        return ok();
    }

    @Permissions.Admin
    @Permissions.Maintenance
    @Operation(description = "Sets or replaces the oauth credential.")
    @PutMapping("/{id}/oauth-credential")
    public IResponse<GitInstanceAdminVO> setOauthCredential(
            @EcmaSafeId @PathVariable Long id,
            @RequestBody @Valid GitInstanceOauthInput input
    ) {
        repo.setOauthCredential(id, input);
        return ok(assembler.adminVO(
            repo.require(id)
        ));
    }

    @Permissions.Admin
    @Permissions.Maintenance
    @Operation(description = "Clears the oauth credential.")
    @DeleteMapping("/{id}/oauth-credential")
    public IResponse<Void> clearOauthCredential(@EcmaSafeId @PathVariable Long id) {
        repo.clearOauthCredential(id);
        return ok();
    }

    @Permissions.Admin
    @Permissions.Maintenance
    @Operation(description = "Updates the Gitea quick link bot config; rejected for other providers.")
    @PutMapping("/{id}/quick-link-config")
    public IResponse<GitInstanceAdminVO> setQuickLinkConfig(
            @EcmaSafeId @PathVariable Long id,
            @RequestBody @Valid GitInstanceQuickLinkConfigInput input
    ) {
        repo.setQuickLinkConfig(id, input);
        return ok(assembler.adminVO(
            repo.require(id)
        ));
    }

    @Permissions.Admin
    @Permissions.Maintenance
    @Operation(description = "Enables quick link; Gitea needs admin/oauth/bot, GitLab needs oauth only.")
    @PostMapping("/{id}/quick-link/enable")
    public IResponse<Void> enableQuickLink(@EcmaSafeId @PathVariable Long id) {
        repo.enableQuickLink(id);
        return ok();
    }

    @Permissions.Admin
    @Permissions.Maintenance
    @Operation(description = "Disables quick link.")
    @PostMapping("/{id}/quick-link/disable")
    public IResponse<Void> disableQuickLink(@EcmaSafeId @PathVariable Long id) {
        repo.disableQuickLink(id);
        return ok();
    }

    @Permissions.Admin
    @Permissions.Maintenance
    @Operation(description = "Enables a git instance.")
    @PostMapping("/{id}/enable")
    public IResponse<Void> enable(
            @EcmaSafeId @PathVariable Long id
    ) {
        repo.enable(id);
        return ok();
    }

    @Permissions.Admin
    @Permissions.Maintenance
    @Operation(description = "Disables a git instance.")
    @PostMapping("/{id}/disable")
    public IResponse<Void> disable(
            @EcmaSafeId @PathVariable Long id
    ) {
        repo.disable(id);
        return ok();
    }
}
