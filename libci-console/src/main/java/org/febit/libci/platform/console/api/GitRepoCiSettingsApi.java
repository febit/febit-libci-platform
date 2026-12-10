/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.api;

import org.febit.lang.protocol.IBasicApi;
import org.febit.lang.protocol.IResponse;
import org.febit.lang.protocol.Page;
import org.febit.lang.protocol.Pagination;
import org.springframework.web.bind.annotation.*;

import org.febit.libci.platform.common.auth.Permissions;
import org.febit.libci.platform.common.domain.access.GitRepoAccess;
import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.common.domain.ci.CiOption;
import org.febit.libci.platform.common.validation.EcmaSafeId;
import org.febit.libci.platform.common.web.JsonApiMapping;
import org.febit.libci.platform.console.assembler.CiSettingsAssembler;
import org.febit.libci.platform.console.auth.ProjectAuthing;
import org.febit.libci.platform.console.model.ci.CiSettingsFilter;
import org.febit.libci.platform.console.model.ci.CiSettingsUpsertForm;
import org.febit.libci.platform.console.model.ci.CiSettingsVO;
import org.febit.libci.platform.console.repository.CiSettingsRepo;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import java.util.List;

@Tag(name = "CI Settings")
@JsonApiMapping({
        "/api/v1/git-repos/{repoId}/ci-settings"
})
@lombok.RequiredArgsConstructor
public class GitRepoCiSettingsApi implements IBasicApi {

    private final CiSettingsRepo repo;
    private final CiSettingsAssembler assembler;
    private final ProjectAuthing authing;
    private final AppAuth auth;

    @Permissions.BasicUser
    @Operation(description = "Returns git repo ci settings by key.")
    @GetMapping("/{key}")
    public IResponse<CiSettingsVO> getByKey(
            @EcmaSafeId @PathVariable Long repoId,
            @PathVariable CiOption key
    ) {
        authing.gitRepos().ensure(GitRepoAccess.VIEW, repoId);
        return ok(assembler.vo(
                repo.require(repoId, key)
        ));
    }

    @Permissions.BasicUser
    @Operation(description = "Returns git repo ci settings effective config path.")
    @GetMapping("/config-path/effective")
    public IResponse<String> getEffectiveConfigPath(
            @EcmaSafeId @PathVariable Long repoId
    ) {
        authing.gitRepos().ensure(GitRepoAccess.VIEW, repoId);
        return ok(repo.values().configPath(repoId));
    }

    @Permissions.BasicUser
    @Operation(description = "Lists git repo ci settings.")
    @PostMapping("/list")
    public IResponse<List<CiSettingsVO>> list(
            @EcmaSafeId @PathVariable Long repoId,
            @RequestBody @Valid CiSettingsFilter form
    ) {
        authing.gitRepos().ensure(GitRepoAccess.VIEW, repoId);
        form.setGitRepoId(repoId);
        return ok(assembler.vo(
            repo.list(form)
        ));
    }

    @Permissions.BasicUser
    @Operation(description = "Searches git repo ci settings.")
    @PostMapping("/search")
    public IResponse<Page<CiSettingsVO>> search(
            @EcmaSafeId @PathVariable Long repoId,
            Pagination page,
            @RequestBody @Valid CiSettingsFilter form
    ) {
        authing.gitRepos().ensure(GitRepoAccess.VIEW, repoId);
        form.setGitRepoId(repoId);
        return ok(assembler.vo(
            repo.search(page, form)
        ));
    }

    @Permissions.BasicUser
    @Operation(description = "Upserts git repo ci settings.")
    @PutMapping("/{key}")
    public IResponse<CiSettingsVO> upsert(
            @EcmaSafeId @PathVariable Long repoId,
            @PathVariable CiOption key,
            @RequestBody @Valid CiSettingsUpsertForm form
    ) {
        authing.gitRepos().ensure(GitRepoAccess.EDIT_CI_SETTINGS, repoId);
        repo.upsert(repoId, key, form.getValue(), auth);
        return ok(assembler.vo(
            repo.require(repoId, key)
        ));
    }

    @Permissions.BasicUser
    @Operation(description = "Deletes git repo ci settings.")
    @DeleteMapping("/{key}")
    public IResponse<Void> delete(
            @EcmaSafeId @PathVariable Long repoId,
            @PathVariable CiOption key
    ) {
        authing.gitRepos().ensure(GitRepoAccess.EDIT_CI_SETTINGS, repoId);
        repo.delete(repoId, key);
        return ok();
    }
}
