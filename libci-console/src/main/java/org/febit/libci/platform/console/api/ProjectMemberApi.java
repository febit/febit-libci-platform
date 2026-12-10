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
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

import org.febit.libci.platform.common.auth.Permissions;
import org.febit.libci.platform.common.domain.access.ProjectAccess;
import org.febit.libci.platform.common.validation.EcmaSafeId;
import org.febit.libci.platform.common.web.JsonApiMapping;
import org.febit.libci.platform.console.assembler.ProjectMemberAssembler;
import org.febit.libci.platform.console.auth.ProjectAuthing;
import org.febit.libci.platform.console.model.project.ProjectMemberFilter;
import org.febit.libci.platform.console.model.project.ProjectMemberPatchForm;
import org.febit.libci.platform.console.model.project.ProjectMemberUpdateForm;
import org.febit.libci.platform.console.model.project.ProjectMemberVO;
import org.febit.libci.platform.console.repository.ProjectMemberRepo;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import java.util.List;

@Tag(name = "Project Members")
@JsonApiMapping("/api/v1/projects/{projectId}/members")
@lombok.RequiredArgsConstructor
public class ProjectMemberApi implements IBasicApi {

    private final ProjectAuthing authing;
    private final ProjectMemberRepo repo;
    private final ProjectMemberAssembler assembler;

    @Permissions.BasicUser
    @Operation(description = "Patches project member roles.")
    @PostMapping("")
    public IResponse<List<ProjectMemberVO>> patchMembers(
            @EcmaSafeId @PathVariable Long projectId,
            @RequestBody @Valid ProjectMemberPatchForm form
    ) {
        authing.project().ensure(ProjectAccess.MANAGE_MEMBERS, projectId);
        repo.setMembers(projectId, form);
        return ok(assembler.vo(
            repo.listByAccountIds(projectId, form.getAccountIds())
        ));
    }

    @Permissions.BasicUser
    @Operation(description = "Lists project member.")
    @GetMapping("")
    public IResponse<List<ProjectMemberVO>> list(
            @EcmaSafeId @PathVariable Long projectId
    ) {
        authing.project().ensure(ProjectAccess.VIEW, projectId);
        return ok(assembler.vo(
            repo.list(projectId)
        ));
    }

    @Permissions.BasicUser
    @Operation(description = "Updates project member.")
    @PutMapping("/{accountId}")
    public IResponse<ProjectMemberVO> update(
            @EcmaSafeId @PathVariable Long projectId,
            @EcmaSafeId @PathVariable Long accountId,
            @RequestBody @Valid ProjectMemberUpdateForm form
    ) {
        authing.project().ensure(ProjectAccess.MANAGE_MEMBERS, projectId);
        repo.update(projectId, accountId, form);
        return ok(assembler.vo(repo.requireMember(projectId, accountId)));
    }

    @Permissions.BasicUser
    @Operation(description = "Removes project member.")
    @DeleteMapping("/{accountId}")
    public IResponse<Void> remove(
            @EcmaSafeId @PathVariable Long projectId,
            @EcmaSafeId @PathVariable Long accountId
    ) {
        authing.project().ensure(ProjectAccess.MANAGE_MEMBERS, projectId);
        repo.remove(projectId, accountId);
        return ok();
    }

    @Permissions.BasicUser
    @Operation(description = "Removes project member by ids.")
    @DeleteMapping(params = "ids")
    public IResponse<Void> removeByIds(
            @EcmaSafeId @PathVariable Long projectId,
            @RequestParam List<@EcmaSafeId Long> ids
    ) {
        authing.project().ensure(ProjectAccess.MANAGE_MEMBERS, projectId);
        repo.removeByIds(projectId, ids);
        return ok();
    }

    @Permissions.BasicUser
    @Operation(description = "Searches project member.")
    @PostMapping("/search")
    public IResponse<Page<ProjectMemberVO>> search(
            @EcmaSafeId @PathVariable Long projectId,
            Pagination page,
            @RequestBody @Valid ProjectMemberFilter form
    ) {
        authing.project().ensure(ProjectAccess.VIEW, projectId);
        return ok(assembler.vo(
            repo.search(projectId, page, form)
        ));
    }
}
