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
import org.febit.libci.platform.console.assembler.ProjectSpaceAssembler;
import org.febit.libci.platform.console.model.projectspace.*;
import org.febit.libci.platform.console.repository.ProjectSpaceRepo;
import org.febit.libci.platform.console.service.ProjectSpaceService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import java.util.List;

@Tag(name = "Admin / Project Spaces")
@JsonApiMapping("/api/v1/admin/project-spaces")
@lombok.RequiredArgsConstructor
public class ProjectSpaceAdminApi implements IBasicApi {

    private final ProjectSpaceRepo repo;
    private final ProjectSpaceAssembler assembler;
    private final ProjectSpaceService service;

    @Permissions.Admin
    @Permissions.Maintenance
    @Operation(description = "Creates a project space.")
    @PostMapping("")
    public IResponse<ProjectSpaceVO> create(
            @RequestBody @Valid ProjectSpaceCreateForm form
    ) {
        return ok(
                assembler.vo(service.create(form))
        );
    }

    @Permissions.Admin
    @Permissions.Maintenance
    @Operation(description = "Updates a project space.")
    @PutMapping("/{id}")
    public IResponse<ProjectSpaceBasicVO> update(
            @EcmaSafeId @PathVariable Long id,
            @RequestBody @Valid ProjectSpaceUpdateForm form
    ) {
        repo.update(id, form);
        return ok(
                assembler.basicVO(repo.require(id))
        );
    }

    @Permissions.Admin
    @Permissions.Maintenance
    @Operation(description = "Moves the space and recomputes full paths for its whole subtree.")
    @PostMapping("/{id}/move")
    public IResponse<Void> move(
            @EcmaSafeId @PathVariable Long id,
            @RequestBody @Valid ProjectSpaceMoveForm form
    ) {
        service.move(id, form);
        return ok();
    }

    @Permissions.Admin
    @Permissions.Maintenance
    @Operation(description = "Lists project spaces.")
    @PostMapping("/list")
    public IResponse<List<ProjectSpaceVO>> list(
            @RequestBody @Valid ProjectSpaceAdminFilter filter
    ) {
        return ok(
                assembler.vo(repo.list(filter))
        );
    }

    @Permissions.Admin
    @Permissions.Maintenance
    @Operation(description = "Searches project spaces.")
    @PostMapping("/search")
    public IResponse<Page<ProjectSpaceVO>> search(
            Pagination page,
            @RequestBody @Valid ProjectSpaceAdminFilter filter
    ) {
        return ok(
                assembler.vo(repo.search(page, filter))
        );
    }

    @Permissions.Admin
    @Permissions.Maintenance
    @Operation(description = "Deletes a project space by id.")
    @DeleteMapping("/{id}")
    public IResponse<Void> deleteById(@EcmaSafeId @PathVariable Long id) {
        repo.deleteById(id);
        return ok();
    }
}
