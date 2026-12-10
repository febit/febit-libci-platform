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
import org.febit.libci.platform.common.domain.access.ProjectAccess;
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

@Tag(name = "Project CI Variables")
@JsonApiMapping({
        "/api/v1/projects/{projectId}/ci-variables"
})
@Validated
@lombok.RequiredArgsConstructor
public class ProjectCiVariableApi implements IBasicApi {

    private final CiVariableRepo common;
    private final CiVariableAssembler assembler;
    private final CiVariableUnmaskService unmask;
    private final ProjectAuthing authing;

    @Permissions.BasicUser
    @Operation(description = "Returns project ci variable by key.")
    @GetMapping("/{key}/{namespace}")
    public IResponse<CiVariableVO> getByKey(
            @EcmaSafeId @PathVariable Long projectId,
            @Size(max = FieldLimits.MAX_CI_VARIABLE_KEY_LENGTH) @PathVariable String key,
            @Size(max = FieldLimits.MAX_NAMESPACE_LENGTH) @PathVariable String namespace,
            @Parameter(
                    description = "Ask for the plaintext; a hidden variable stays sealed and the call is denied"
            )
            @Nullable @RequestParam(required = false) Boolean unmasked
    ) {
        authing.project().ensure(ProjectAccess.VIEW, projectId);
        var po = common.projectView().require(projectId, key, namespace);
        var vo = assembler.vo(po);
        unmask.revealMasked(vo, resolveUnmasked(unmasked, projectId));
        return ok(vo);
    }

    @Permissions.BasicUser
    @Operation(description = "Lists project ci variable.")
    @PostMapping("/list")
    public IResponse<List<CiVariableVO>> list(
            @EcmaSafeId @PathVariable Long projectId,
            @RequestBody @Valid CiVariableFilter form
    ) {
        authing.project().ensure(ProjectAccess.VIEW, projectId);
        form.limitScope(CiVariableScope.PROJECT, projectId, null);
        var vos = assembler.vo(common.list(form));
        return ok(resolveUnmasked(form.getUnmasked(), projectId) ? unmask.revealMaskedAll(vos) : vos);
    }

    @Permissions.BasicUser
    @Operation(description = "Searches project ci variable.")
    @PostMapping("/search")
    public IResponse<Page<CiVariableVO>> search(
            @EcmaSafeId @PathVariable Long projectId,
            Pagination page,
            @RequestBody @Valid CiVariableFilter form
    ) {
        authing.project().ensure(ProjectAccess.VIEW, projectId);
        form.limitScope(CiVariableScope.PROJECT, projectId, null);
        var result = assembler.vo(common.search(page, form));
        return ok(resolveUnmasked(form.getUnmasked(), projectId) ? unmask.revealMaskedAll(result) : result);
    }

    @Permissions.BasicUser
    @Operation(description = "Creates or updates project ci variable.")
    @PostMapping("")
    public IResponse<CiVariableVO> upsert(
            @EcmaSafeId @PathVariable Long projectId,
            @RequestBody @Valid CiVariableUpsertForm form
    ) {
        authing.project().ensure(ProjectAccess.MANAGE_VARIABLES, projectId);
        common.upsertProject(projectId, form);
        var vo = assembler.vo(
                common.projectView().require(projectId, form.getKey(), form.getNamespace())
        );
        unmask.revealMasked(vo);
        return ok(vo);
    }

    @Permissions.BasicUser
    @Operation(description = "Updates project ci variable.")
    @PutMapping("/{key}/{namespace}")
    public IResponse<CiVariableVO> update(
            @EcmaSafeId @PathVariable Long projectId,
            @Size(max = FieldLimits.MAX_CI_VARIABLE_KEY_LENGTH) @PathVariable String key,
            @Size(max = FieldLimits.MAX_NAMESPACE_LENGTH) @PathVariable String namespace,
            @RequestBody @Valid CiVariableUpsertForm form
    ) {
        authing.project().ensure(ProjectAccess.MANAGE_VARIABLES, projectId);
        common.updateProject(projectId, key, namespace, form);
        var vo = assembler.vo(common.projectView().require(projectId, key, namespace));
        unmask.revealMasked(vo);
        return ok(vo);
    }

    @Permissions.BasicUser
    @Operation(description = "Deletes project ci variable.")
    @DeleteMapping("/{key}/{namespace}")
    public IResponse<Void> delete(
            @EcmaSafeId @PathVariable Long projectId,
            @Size(max = FieldLimits.MAX_CI_VARIABLE_KEY_LENGTH) @PathVariable String key,
            @Size(max = FieldLimits.MAX_NAMESPACE_LENGTH) @PathVariable String namespace
    ) {
        authing.project().ensure(ProjectAccess.MANAGE_VARIABLES, projectId);
        common.deleteProject(projectId, key, namespace);
        return ok();
    }

    private boolean resolveUnmasked(@Nullable Boolean requested, Long projectId) {
        if (!Boolean.TRUE.equals(requested)) {
            return false;
        }
        authing.project().ensure(ProjectAccess.MANAGE_VARIABLES, projectId);
        return true;
    }
}
