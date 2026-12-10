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
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;

import org.febit.libci.platform.common.auth.Permissions;
import org.febit.libci.platform.common.domain.access.SpaceAccess;
import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.common.validation.EcmaSafeId;
import org.febit.libci.platform.common.web.JsonApiMapping;
import org.febit.libci.platform.console.assembler.ProjectSpaceAssembler;
import org.febit.libci.platform.console.assembler.ProjectSpaceMemberAssembler;
import org.febit.libci.platform.console.assembler.ProjectSpaceMembershipAssembler;
import org.febit.libci.platform.console.auth.ProjectSpaceAuthing;
import org.febit.libci.platform.console.model.projectspace.ProjectSpaceCreateForm;
import org.febit.libci.platform.console.model.projectspace.ProjectSpaceFilter;
import org.febit.libci.platform.console.model.projectspace.ProjectSpaceMemberVO;
import org.febit.libci.platform.console.model.projectspace.ProjectSpaceMembershipVO;
import org.febit.libci.platform.console.model.projectspace.ProjectSpaceMoveForm;
import org.febit.libci.platform.console.model.projectspace.ProjectSpacePathForm;
import org.febit.libci.platform.console.model.projectspace.ProjectSpaceUpdateForm;
import org.febit.libci.platform.console.model.projectspace.ProjectSpaceVO;
import org.febit.libci.platform.console.model.projectspace.ProjectSpaceVisibilityForm;
import org.febit.libci.platform.console.repository.ProjectSpaceMemberRepo;
import org.febit.libci.platform.console.repository.ProjectSpaceRepo;
import org.febit.libci.platform.console.service.ProjectSpaceService;
import org.febit.libci.platform.console.util.ConsoleErrors;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;

import java.util.List;

@Tag(name = "Project Spaces")
@JsonApiMapping("/api/v1/project-spaces")
@Validated
@lombok.RequiredArgsConstructor
public class ProjectSpaceApi implements IBasicApi {

    private final AppAuth auth;
    private final ProjectSpaceRepo repo;
    private final ProjectSpaceAssembler spaceAssembler;
    private final ProjectSpaceMemberAssembler spaceMemberAssembler;
    private final ProjectSpaceService service;
    private final ProjectSpaceMemberRepo memberRepo;
    private final ProjectSpaceAuthing authing;
    private final ProjectSpaceMembershipAssembler membershipAssembler;

    @Permissions.BasicUser
    @Operation(description = "Returns project space by id.")
    @GetMapping("/{id}")
    public IResponse<ProjectSpaceVO> getById(
            @EcmaSafeId @PathVariable Long id
    ) {
        authing.space().ensure(SpaceAccess.VIEW, id);
        var vo = spaceAssembler.vo(repo.require(id));
        membershipAssembler.fill(vo);
        return ok(vo);
    }

    @Permissions.BasicUser
    @Operation(description = "Returns project space by full path.")
    @GetMapping("/by-path/{*fullPath}")
    public IResponse<ProjectSpaceVO> getByFullPath(
            @Size(max = 255) @PathVariable String fullPath
    ) {
        // A `{*...}` variable captures its leading slash; stored paths never have one.
        var path = fullPath.startsWith("/") ? fullPath.substring(1) : fullPath;
        var po = repo.findByFullPath(path);
        ConsoleErrors.CONSOLE_PROJECT_SPACE_NOT_FOUND.whenNull(po, "Project-space not found: {0}", path);
        assert po != null;
        authing.space().ensure(SpaceAccess.VIEW, po.getId());
        var vo = spaceAssembler.vo(po);
        membershipAssembler.fill(vo);
        return ok(vo);
    }

    @Permissions.BasicUser
    @Operation(description = "Returns project space my membership.")
    @GetMapping("/{id}/my-membership")
    @ApiResponse(
            responseCode = "404",
            description = "Not found; also answered for callers without access, so existence is not disclosed"
    )
    public IResponse<ProjectSpaceMembershipVO> myMembership(
            @EcmaSafeId @PathVariable Long id
    ) {
        var admin = authing.isAdmin();
        var role = authing.myRole(id);
        ConsoleErrors.CONSOLE_PROJECT_SPACE_NOT_FOUND.whenFalse(
                admin || role != null,
                "Project-space not found: {0}", id
        );
        return ok(membershipAssembler.vo(id, admin, role));
    }

    @Permissions.BasicUser
    @Operation(description = "Updates project space.")
    @PutMapping("/{id}")
    public IResponse<ProjectSpaceVO> update(
            @EcmaSafeId @PathVariable Long id,
            @RequestBody @Valid ProjectSpaceUpdateForm form
    ) {
        authing.space().ensure(SpaceAccess.MANAGE_SETTINGS, id);
        repo.update(id, form);
        return ok(spaceAssembler.vo(
            repo.require(id)
        ));
    }

    @Permissions.BasicUser
    @Operation(description = "Creates project space.")
    @PostMapping("")
    public IResponse<ProjectSpaceVO> create(
            @RequestBody @Valid ProjectSpaceCreateForm form
    ) {
        var parentId = ProjectSpaceRepo.normalizeParentId(form.getParentId());
        if (parentId == ProjectSpaceRepo.ROOT_SPACE_ID) {
            authing.requireAdmin();
        } else {
            authing.space().ensure(SpaceAccess.CREATE_CHILD, parentId);
        }
        return ok(spaceAssembler.vo(
                service.create(form)
        ));
    }

    @Permissions.BasicUser
    @Operation(description = "Lists project space.")
    @PostMapping("/list")
    public IResponse<List<ProjectSpaceVO>> list(
            @RequestBody @Valid ProjectSpaceFilter filter
    ) {
        filter.setAccessBy(auth.sid());
        var vos = spaceAssembler.vo(repo.list(filter));
        membershipAssembler.fillAll(vos);
        return ok(vos);
    }

    @Permissions.BasicUser
    @Operation(description = "Searches project space.")
    @PostMapping("/search")
    public IResponse<Page<ProjectSpaceVO>> search(
            Pagination page,
            @RequestBody @Valid ProjectSpaceFilter filter
    ) {
        filter.setAccessBy(auth.sid());
        var result = spaceAssembler.vo(repo.search(page, filter));
        membershipAssembler.fillAll(result.getRows());
        return ok(result);
    }

    @Permissions.BasicUser
    @Operation(description = "Lists project space admins.")
    @GetMapping("/{id}/admins")
    public IResponse<List<ProjectSpaceMemberVO>> listAdmins(
            @EcmaSafeId @PathVariable Long id
    ) {
        authing.space().ensure(SpaceAccess.VIEW, id);
        repo.require(id);
        return ok(spaceMemberAssembler.vo(
            memberRepo.listAdmins(id)
        ));
    }

    @Permissions.BasicUser
    @Operation(description = "Moves project space.")
    @PostMapping("/{id}/move")
    public IResponse<ProjectSpaceVO> move(
            @EcmaSafeId @PathVariable Long id,
            @RequestBody @Valid ProjectSpaceMoveForm form
    ) {
        authing.space().ensure(SpaceAccess.MOVE, id);
        service.move(id, form);
        return ok(spaceAssembler.vo(
                repo.require(id)
        ));
    }

    @Permissions.BasicUser
    @Operation(description = "Renames the path and recomputes the stored full path.")
    @PutMapping("/{id}/path")
    public IResponse<ProjectSpaceVO> updatePath(
            @EcmaSafeId @PathVariable Long id,
            @RequestBody @Valid ProjectSpacePathForm form
    ) {
        authing.space().ensure(SpaceAccess.MANAGE_SETTINGS, id);
        service.patchPath(id, form.getPath());
        return ok(spaceAssembler.vo(
                repo.require(id)
        ));
    }

    @Permissions.BasicUser
    @Operation(description = "Patches project space visibility.")
    @PutMapping("/{id}/visibility")
    public IResponse<ProjectSpaceVO> updateVisibility(
            @EcmaSafeId @PathVariable Long id,
            @RequestBody @Valid ProjectSpaceVisibilityForm form
    ) {
        authing.space().ensure(SpaceAccess.MANAGE_SETTINGS, id);
        repo.patchVisibility(id, form.getVisibility());
        return ok(spaceAssembler.vo(
            repo.require(id)
        ));
    }

}
