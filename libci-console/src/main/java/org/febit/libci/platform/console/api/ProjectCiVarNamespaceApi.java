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

import org.febit.libci.platform.common.auth.Permissions;
import org.febit.libci.platform.common.domain.access.ProjectAccess;
import org.febit.libci.platform.common.validation.EcmaSafeId;
import org.febit.libci.platform.common.web.JsonApiMapping;
import org.febit.libci.platform.console.assembler.CiVarNamespaceAssembler;
import org.febit.libci.platform.console.auth.ProjectAuthing;
import org.febit.libci.platform.console.model.ci.CiVarNamespaceFilter;
import org.febit.libci.platform.console.model.ci.CiVarNamespaceForm;
import org.febit.libci.platform.console.model.ci.CiVarNamespaceVO;
import org.febit.libci.platform.console.repository.CiVarNamespaceRepo;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;

import java.util.List;

@Tag(name = "CI Var Namespace")
@JsonApiMapping({
        "/api/v1/projects/{projectId}/ci-var-namespaces"
})
@Validated
@lombok.RequiredArgsConstructor
public class ProjectCiVarNamespaceApi implements IBasicApi {

    private final CiVarNamespaceRepo repo;
    private final CiVarNamespaceAssembler assembler;
    private final ProjectAuthing authing;

    @Permissions.BasicUser
    @Operation(description = "Returns project ci var namespace by name.")
    @GetMapping("/{name}")
    public IResponse<CiVarNamespaceVO> getByName(
            @EcmaSafeId @PathVariable Long projectId,
            @Size(max = 255) @PathVariable String name
    ) {
        authing.project().ensure(ProjectAccess.VIEW, projectId);
        return ok(assembler.vo(
                repo.require(projectId, name)
        ));
    }

    @Permissions.BasicUser
    @Operation(description = "Lists project ci var namespace.")
    @PostMapping("/list")
    public IResponse<List<CiVarNamespaceVO>> list(
            @EcmaSafeId @PathVariable Long projectId,
            @RequestBody @Valid CiVarNamespaceFilter form
    ) {
        authing.project().ensure(ProjectAccess.VIEW, projectId);
        form.setProjectId(projectId);
        return ok(assembler.vo(
            repo.list(form)
        ));
    }

    @Permissions.BasicUser
    @Operation(description = "Searches project ci var namespace.")
    @PostMapping("/search")
    public IResponse<Page<CiVarNamespaceVO>> search(
            @EcmaSafeId @PathVariable Long projectId,
            Pagination page,
            @RequestBody @Valid CiVarNamespaceFilter form
    ) {
        authing.project().ensure(ProjectAccess.VIEW, projectId);
        form.setProjectId(projectId);
        return ok(assembler.vo(
            repo.search(page, form)
        ));
    }

    @Permissions.BasicUser
    @Operation(description = "Creates project ci var namespace.")
    @PostMapping("")
    public IResponse<CiVarNamespaceVO> create(
            @EcmaSafeId @PathVariable Long projectId,
            @RequestBody @Valid CiVarNamespaceForm form
    ) {
        authing.project().ensure(ProjectAccess.MANAGE_SETTINGS, projectId);
        form.setProjectId(projectId);
        return ok(assembler.vo(
                repo.create(form)
        ));
    }

    @Permissions.BasicUser
    @Operation(description = "Updates project ci var namespace.")
    @PutMapping("/{name}")
    public IResponse<CiVarNamespaceVO> update(
            @EcmaSafeId @PathVariable Long projectId,
            @Size(max = 255) @PathVariable String name,
            @RequestBody @Valid CiVarNamespaceForm form
    ) {
        authing.project().ensure(ProjectAccess.MANAGE_SETTINGS, projectId);
        repo.update(projectId, name, form);
        return ok(assembler.vo(
            repo.require(projectId, form.getName())
        ));
    }

    @Permissions.BasicUser
    @Operation(description = "Deletes project ci var namespace.")
    @DeleteMapping("/{name}")
    public IResponse<Void> delete(
            @EcmaSafeId @PathVariable Long projectId,
            @Size(max = 255) @PathVariable String name
    ) {
        authing.project().ensure(ProjectAccess.MANAGE_SETTINGS, projectId);
        repo.delete(projectId, name);
        return ok();
    }
}
