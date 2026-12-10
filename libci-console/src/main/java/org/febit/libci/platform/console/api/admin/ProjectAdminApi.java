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
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;

import org.febit.libci.platform.common.auth.Permissions;
import org.febit.libci.platform.common.validation.EcmaSafeId;
import org.febit.libci.platform.common.web.JsonApiMapping;
import org.febit.libci.platform.console.assembler.ProjectAssembler;
import org.febit.libci.platform.console.model.project.ProjectAdminFilter;
import org.febit.libci.platform.console.model.project.ProjectBasicVO;
import org.febit.libci.platform.console.model.project.ProjectPathForm;
import org.febit.libci.platform.console.model.project.ProjectPathVO;
import org.febit.libci.platform.console.model.project.ProjectUpdateForm;
import org.febit.libci.platform.console.model.project.ProjectVO;
import org.febit.libci.platform.console.model.project.ProjectVisibilityForm;
import org.febit.libci.platform.console.model.project.ProjectVisibilityVO;
import org.febit.libci.platform.console.repository.ProjectRepo;
import org.febit.libci.platform.console.service.admin.ProjectAdminService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@Tag(name = "Admin / Projects")
@JsonApiMapping("/api/v1/admin/projects")
@lombok.RequiredArgsConstructor
public class ProjectAdminApi implements IBasicApi {

    private final ProjectRepo repo;
    private final ProjectAssembler assembler;
    private final ProjectAdminService service;

    @Permissions.Admin
    @Permissions.Maintenance
    @Operation(description = "Searches projects.")
    @PostMapping("/search")
    public IResponse<Page<ProjectVO>> search(
            Pagination page,
            @RequestBody @Valid ProjectAdminFilter filter
    ) {
        return ok(assembler.vo(repo.search(page, filter)));
    }

    @Permissions.Admin
    @Permissions.Maintenance
    @Operation(description = "Updates a project.")
    @PutMapping("/{id}")
    public IResponse<ProjectBasicVO> update(
            @EcmaSafeId @PathVariable Long id,
            @RequestBody @Valid ProjectUpdateForm form
    ) {
        service.update(id, form);
        return ok(
                assembler.basicVO(repo.require(id))
        );
    }

    @Permissions.Admin
    @Permissions.Maintenance
    @Operation(description = "Updates a project's visibility.")
    @PutMapping("/{id}/visibility")
    public IResponse<ProjectVisibilityVO> updateVisibility(
            @EcmaSafeId @PathVariable Long id,
            @RequestBody @Valid ProjectVisibilityForm form
    ) {
        service.patchVisibility(id, form);
        return ok(
                assembler.visibilityVO(repo.require(id))
        );
    }

    @Permissions.Admin
    @Permissions.Maintenance
    @Operation(description = "Renames the path and recomputes the stored full path.")
    @PutMapping("/{id}/path")
    public IResponse<ProjectPathVO> updatePath(
            @EcmaSafeId @PathVariable Long id,
            @RequestBody @Valid ProjectPathForm form
    ) {
        service.patchPath(id, form);
        return ok(
                assembler.pathVO(repo.require(id))
        );
    }

    @Permissions.Admin
    @Permissions.Maintenance
    @Operation(description = "Archives a project.")
    @PostMapping("/{id}/archive")
    public IResponse<Void> archive(
            @EcmaSafeId @PathVariable Long id
    ) {
        service.archive(id);
        return ok();
    }

    @Permissions.Admin
    @Permissions.Maintenance
    @Operation(description = "Unarchives a project.")
    @PostMapping("/{id}/unarchive")
    public IResponse<Void> unarchive(
            @EcmaSafeId @PathVariable Long id
    ) {
        service.unarchive(id);
        return ok();
    }

    @Permissions.Admin
    @Operation(description = "Deletes a project by id.")
    @DeleteMapping("/{id}")
    public IResponse<Void> deleteById(
            @EcmaSafeId @PathVariable Long id
    ) {
        service.deleteById(id);
        return ok();
    }
}
