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
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

import org.febit.libci.platform.common.auth.Permissions;
import org.febit.libci.platform.common.domain.access.GitRepoAccess;
import org.febit.libci.platform.common.domain.ci.CiVariableScope;
import org.febit.libci.platform.common.validation.EcmaSafeId;
import org.febit.libci.platform.common.validation.FieldLimits;
import org.febit.libci.platform.common.web.JsonApiMapping;
import org.febit.libci.platform.console.assembler.CiVariableAssembler;
import org.febit.libci.platform.console.auth.ProjectAuthing;
import org.febit.libci.platform.console.model.ci.CiVariableFilter;
import org.febit.libci.platform.console.model.ci.CiVariableUpsertForm;
import org.febit.libci.platform.console.model.ci.CiVariableVO;
import org.febit.libci.platform.console.repository.CiVariableRepo;
import org.febit.libci.platform.console.service.CiVariableUnmaskService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

import java.util.List;

@Tag(name = "Git Repo CI Variables")
@JsonApiMapping({
        "/api/v1/git-repos/{repoId}/ci-variables"
})
@Validated
@lombok.RequiredArgsConstructor
public class GitRepoCiVariableApi implements IBasicApi {

    private final CiVariableRepo common;
    private final CiVariableAssembler assembler;
    private final CiVariableUnmaskService unmask;
    private final ProjectAuthing authing;

    @Permissions.BasicUser
    @Operation(description = "Returns git repo ci variable by key.")
    @GetMapping("/{key}/{namespace}")
    public IResponse<CiVariableVO> getByKey(
            @EcmaSafeId @PathVariable Long repoId,
            @Size(max = FieldLimits.MAX_CI_VARIABLE_KEY_LENGTH) @PathVariable String key,
            @Size(max = FieldLimits.MAX_NAMESPACE_LENGTH) @PathVariable String namespace,
            @Parameter(
                    description = "Ask for the plaintext; a hidden variable stays sealed and the call is denied"
            )
            @Nullable @RequestParam(required = false) Boolean unmasked
    ) {
        authing.gitRepos().ensure(GitRepoAccess.VIEW, repoId);
        var po = common.gitRepoView().require(repoId, key, namespace);
        var vo = assembler.vo(po);
        unmask.revealMasked(vo, resolveUnmasked(unmasked, repoId));
        return ok(vo);
    }

    @Permissions.BasicUser
    @Operation(description = "Lists git repo ci variable.")
    @PostMapping("/list")
    public IResponse<List<CiVariableVO>> list(
            @EcmaSafeId @PathVariable Long repoId,
            @RequestBody @Valid CiVariableFilter form
    ) {
        authing.gitRepos().ensure(GitRepoAccess.VIEW, repoId);
        form.limitScope(CiVariableScope.GIT_REPO, null, repoId);
        var vos = assembler.vo(common.list(form));
        return ok(resolveUnmasked(form.getUnmasked(), repoId) ? unmask.revealMaskedAll(vos) : vos);
    }

    @Permissions.BasicUser
    @Operation(description = "Searches git repo ci variable.")
    @PostMapping("/search")
    public IResponse<Page<CiVariableVO>> search(
            @EcmaSafeId @PathVariable Long repoId,
            Pagination page,
            @RequestBody @Valid CiVariableFilter form
    ) {
        authing.gitRepos().ensure(GitRepoAccess.VIEW, repoId);
        form.limitScope(CiVariableScope.GIT_REPO, null, repoId);
        var result = assembler.vo(common.search(page, form));
        return ok(resolveUnmasked(form.getUnmasked(), repoId) ? unmask.revealMaskedAll(result) : result);
    }

    @Permissions.BasicUser
    @Operation(description = "Creates or updates git repo ci variable.")
    @PostMapping("")
    public IResponse<CiVariableVO> upsert(
            @EcmaSafeId @PathVariable Long repoId,
            @RequestBody @Valid CiVariableUpsertForm form
    ) {
        authing.gitRepos().ensure(GitRepoAccess.MANAGE_VARS, repoId);
        common.upsertRepo(repoId, form);
        var vo = assembler.vo(
                common.gitRepoView().require(repoId, form.getKey(), form.getNamespace())
        );
        unmask.revealMasked(vo);
        return ok(vo);
    }

    @Permissions.BasicUser
    @Operation(description = "Updates git repo ci variable.")
    @PutMapping("/{key}/{namespace}")
    public IResponse<CiVariableVO> update(
            @EcmaSafeId @PathVariable Long repoId,
            @Size(max = FieldLimits.MAX_CI_VARIABLE_KEY_LENGTH) @PathVariable String key,
            @Size(max = FieldLimits.MAX_NAMESPACE_LENGTH) @PathVariable String namespace,
            @RequestBody @Valid CiVariableUpsertForm form
    ) {
        authing.gitRepos().ensure(GitRepoAccess.MANAGE_VARS, repoId);
        common.updateRepo(repoId, key, namespace, form);
        var vo = assembler.vo(common.gitRepoView().require(repoId, key, namespace));
        unmask.revealMasked(vo);
        return ok(vo);
    }

    @Permissions.BasicUser
    @Operation(description = "Deletes git repo ci variable.")
    @DeleteMapping("/{key}/{namespace}")
    public IResponse<Void> delete(
            @EcmaSafeId @PathVariable Long repoId,
            @Size(max = FieldLimits.MAX_CI_VARIABLE_KEY_LENGTH) @PathVariable String key,
            @Size(max = FieldLimits.MAX_NAMESPACE_LENGTH) @PathVariable String namespace
    ) {
        authing.gitRepos().ensure(GitRepoAccess.MANAGE_VARS, repoId);
        common.deleteRepo(repoId, key, namespace);
        return ok();
    }

    private boolean resolveUnmasked(@Nullable Boolean requested, Long gitRepoId) {
        if (!Boolean.TRUE.equals(requested)) {
            return false;
        }
        authing.gitRepos().ensure(GitRepoAccess.MANAGE_VARS, gitRepoId);
        return true;
    }
}
