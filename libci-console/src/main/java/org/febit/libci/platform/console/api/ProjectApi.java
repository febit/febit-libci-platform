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
import org.febit.libci.platform.common.domain.access.SpaceAccess;
import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.common.validation.EcmaSafeId;
import org.febit.libci.platform.common.web.JsonApiMapping;
import org.febit.libci.platform.console.assembler.ProjectAssembler;
import org.febit.libci.platform.console.assembler.ProjectMembershipAssembler;
import org.febit.libci.platform.console.assembler.ProjectStarAssembler;
import org.febit.libci.platform.console.auth.ProjectAuthing;
import org.febit.libci.platform.console.auth.ProjectSpaceAuthing;
import org.febit.libci.platform.console.model.lite.ProjectLiteVO;
import org.febit.libci.platform.console.model.project.ProjectCreateForm;
import org.febit.libci.platform.console.model.project.ProjectFilter;
import org.febit.libci.platform.console.model.project.ProjectMembershipVO;
import org.febit.libci.platform.console.model.project.ProjectMembershipsForm;
import org.febit.libci.platform.console.model.project.ProjectPathForm;
import org.febit.libci.platform.console.model.project.ProjectUpdateForm;
import org.febit.libci.platform.console.model.project.ProjectVO;
import org.febit.libci.platform.console.model.project.ProjectVisibilityForm;
import org.febit.libci.platform.console.repository.ProjectRepo;
import org.febit.libci.platform.console.service.ProjectService;
import org.febit.libci.platform.console.support.ArchivedGuard;
import org.febit.libci.platform.console.util.ConsoleErrors;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;

import java.util.List;

@Tag(name = "Projects")
@JsonApiMapping("/api/v1/projects")
@Validated
@lombok.RequiredArgsConstructor
public class ProjectApi implements IBasicApi {

    private final AppAuth auth;
    private final ProjectRepo repo;
    private final ProjectAssembler projectAssembler;
    private final ProjectService service;
    private final ProjectAuthing authing;
    private final ProjectSpaceAuthing spaceAuthing;
    private final ProjectMembershipAssembler membershipAssembler;
    private final ProjectStarAssembler starAssembler;
    private final ArchivedGuard guard;

    @Permissions.BasicUser
    @Operation(description = "Returns project by id.")
    @GetMapping("/{id}")
    public IResponse<ProjectVO> getById(
            @EcmaSafeId @PathVariable Long id
    ) {
        authing.project().ensure(ProjectAccess.VIEW, id);
        var vo = projectAssembler.vo(repo.require(id));
        membershipAssembler.fill(vo);
        starAssembler.fill(vo);
        return ok(vo);
    }

    @Permissions.BasicUser
    @Operation(description = "Returns project by full path.")
    @GetMapping("/by-path/{*fullPath}")
    public IResponse<ProjectVO> getByFullPath(
            @Size(max = 255) @PathVariable String fullPath
    ) {
        var path = fullPath.startsWith("/") ? fullPath.substring(1) : fullPath;
        var po = repo.findByFullPath(path);
        ConsoleErrors.CONSOLE_PROJECT_NOT_FOUND.whenNull(po, "Project not found: {0}", path);
        assert po != null;
        authing.project().ensure(ProjectAccess.VIEW, po.getId());
        var vo = projectAssembler.vo(po);
        membershipAssembler.fill(vo);
        starAssembler.fill(vo);
        return ok(vo);
    }

    @Permissions.BasicUser
    @Operation(description = "Returns project my membership.")
    @GetMapping("/{id}/my-membership")
    @ApiResponse(
            responseCode = "404",
            description = "Not found; also answered for callers without access, so existence is not disclosed"
    )
    public IResponse<ProjectMembershipVO> myMembership(
            @EcmaSafeId @PathVariable Long id
    ) {
        var admin = authing.isAdmin();
        var roles = authing.myRoles(id);
        ConsoleErrors.CONSOLE_PROJECT_NOT_FOUND.whenFalse(admin || !roles.isEmpty(), "Project not found: {0}", id);
        return ok(membershipAssembler.vo(id, admin, roles));
    }

    @Permissions.BasicUser
    @Operation(description = "Creates project.")
    @PostMapping("")
    public IResponse<ProjectVO> create(
            @RequestBody @Valid ProjectCreateForm form
    ) {
        var spaceId = form.getSpaceId();
        spaceAuthing.space().ensure(SpaceAccess.CREATE_PROJECT, spaceId);
        return ok(projectAssembler.vo(
                service.create(spaceId, form)
        ));
    }

    @Permissions.BasicUser
    @Operation(description = "Updates project.")
    @PutMapping("/{id}")
    public IResponse<ProjectVO> update(
            @EcmaSafeId @PathVariable Long id,
            @RequestBody @Valid ProjectUpdateForm form
    ) {
        authing.project().ensure(ProjectAccess.MANAGE_SETTINGS, id);
        repo.update(id, form);
        return ok(projectAssembler.vo(
            repo.require(id)
        ));
    }

    @Permissions.BasicUser
    @Operation(description = "Archives the project and revokes its scoped credentials.")
    @PostMapping("/{id}/archive")
    public IResponse<Void> archive(
            @EcmaSafeId @PathVariable Long id
    ) {
        authing.project().ensure(ProjectAccess.MANAGE_SETTINGS, id);
        service.archive(id);
        return ok();
    }

    @Permissions.BasicUser
    @Operation(description = "Unarchives the project; revoked credentials are not restored.")
    @PostMapping("/{id}/unarchive")
    public IResponse<Void> unarchive(
            @EcmaSafeId @PathVariable Long id
    ) {
        authing.project().ensure(ProjectAccess.MANAGE_SETTINGS, id);
        guard.requireProjectArchived(id);
        repo.patchArchived(id, false);
        return ok();
    }

    @Permissions.BasicUser
    @Operation(description = "Renames the path and recomputes the stored full path.")
    @PutMapping("/{id}/path")
    public IResponse<ProjectVO> updatePath(
            @EcmaSafeId @PathVariable Long id,
            @RequestBody @Valid ProjectPathForm form
    ) {
        authing.project().ensure(ProjectAccess.MANAGE_SETTINGS, id);
        repo.patchPath(id, form.getPath());
        return ok(projectAssembler.vo(
            repo.require(id)
        ));
    }

    @Permissions.BasicUser
    @Operation(description = "Patches project visibility.")
    @PutMapping("/{id}/visibility")
    public IResponse<ProjectVO> updateVisibility(
            @EcmaSafeId @PathVariable Long id,
            @RequestBody @Valid ProjectVisibilityForm form
    ) {
        authing.project().ensure(ProjectAccess.MANAGE_SETTINGS, id);
        repo.patchVisibility(id, form.getVisibility());
        return ok(projectAssembler.vo(
            repo.require(id)
        ));
    }

    @Permissions.BasicUser
    @Operation(description = "Deletes project.")
    @DeleteMapping("/{id}")
    public IResponse<Void> deleteById(
            @EcmaSafeId @PathVariable Long id
    ) {
        authing.project().ensure(ProjectAccess.DELETE, id);
        service.deleteById(id);
        return ok();
    }

    @Permissions.BasicUser
    @Operation(description = "Returns project my memberships.")
    @PostMapping("/my-memberships")
    public IResponse<List<ProjectMembershipVO>> myMemberships(
            @RequestBody @Valid ProjectMembershipsForm form
    ) {
        return ok(
                membershipAssembler.listByProjects(form.getProjectIds())
        );
    }

    @Permissions.BasicUser
    @Operation(description = "Lists projects.")
    @PostMapping("/list")
    public IResponse<List<ProjectLiteVO>> list(
            @RequestBody @Valid ProjectFilter filter
    ) {
        filter.setAccessBy(auth.sid());
        var vos = projectAssembler.liteVO(repo.list(filter));
        membershipAssembler.fillAll(vos);
        return ok(vos);
    }

    @Permissions.BasicUser
    @Operation(description = "Searches project.")
    @PostMapping("/search")
    public IResponse<Page<ProjectVO>> search(
            Pagination page,
            @RequestBody @Valid ProjectFilter filter
    ) {
        filter.setAccessBy(auth.sid());
        var result = projectAssembler.vo(repo.search(page, filter));
        membershipAssembler.fillAll(result.getRows());
        starAssembler.fillAll(result.getRows());
        return ok(result);
    }
}
