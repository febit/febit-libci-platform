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
import org.febit.libci.platform.common.domain.access.SpaceAccess;
import org.febit.libci.platform.common.validation.EcmaSafeId;
import org.febit.libci.platform.common.web.JsonApiMapping;
import org.febit.libci.platform.console.assembler.ProjectSpaceMemberAssembler;
import org.febit.libci.platform.console.auth.ProjectSpaceAuthing;
import org.febit.libci.platform.console.model.projectspace.ProjectSpaceMemberFilter;
import org.febit.libci.platform.console.model.projectspace.ProjectSpaceMemberPatchForm;
import org.febit.libci.platform.console.model.projectspace.ProjectSpaceMemberUpdateForm;
import org.febit.libci.platform.console.model.projectspace.ProjectSpaceMemberVO;
import org.febit.libci.platform.console.repository.ProjectSpaceMemberRepo;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import java.util.List;

@Tag(name = "Project Space Members")
@JsonApiMapping("/api/v1/project-spaces/{spaceId}/members")
@lombok.RequiredArgsConstructor
public class ProjectSpaceMemberApi implements IBasicApi {

    private final ProjectSpaceAuthing authing;
    private final ProjectSpaceMemberRepo repo;
    private final ProjectSpaceMemberAssembler assembler;

    @Permissions.BasicUser
    @Operation(description = "Patches project space member roles.")
    @PostMapping("")
    public IResponse<List<ProjectSpaceMemberVO>> patchMembers(
            @EcmaSafeId @PathVariable Long spaceId,
            @RequestBody @Valid ProjectSpaceMemberPatchForm form
    ) {
        authing.space().ensure(SpaceAccess.MANAGE_SETTINGS, spaceId);
        repo.add(spaceId, form);
        return ok(assembler.vo(
                repo.listByAccountIds(spaceId, form.getAccountIds())
        ));
    }

    @Permissions.BasicUser
    @Operation(description = "Lists project space member.")
    @GetMapping("")
    public IResponse<List<ProjectSpaceMemberVO>> list(
            @EcmaSafeId @PathVariable Long spaceId
    ) {
        authing.space().ensure(SpaceAccess.VIEW, spaceId);
        return ok(
                assembler.vo(repo.list(spaceId))
        );
    }

    @Permissions.BasicUser
    @Operation(description = "Updates project space member.")
    @PutMapping("/{accountId}")
    public IResponse<ProjectSpaceMemberVO> update(
            @EcmaSafeId @PathVariable Long spaceId,
            @EcmaSafeId @PathVariable Long accountId,
            @RequestBody @Valid ProjectSpaceMemberUpdateForm form
    ) {
        authing.space().ensure(SpaceAccess.MANAGE_SETTINGS, spaceId);
        repo.update(spaceId, accountId, form);
        return ok(assembler.vo(repo.requireMember(spaceId, accountId)));
    }

    @Permissions.BasicUser
    @Operation(description = "Removes project space member.")
    @DeleteMapping("/{accountId}")
    public IResponse<Void> remove(
            @EcmaSafeId @PathVariable Long spaceId,
            @EcmaSafeId @PathVariable Long accountId
    ) {
        authing.space().ensure(SpaceAccess.MANAGE_SETTINGS, spaceId);
        repo.remove(spaceId, accountId);
        return ok();
    }

    @Permissions.BasicUser
    @Operation(description = "Removes project space member by ids.")
    @DeleteMapping(params = "ids")
    public IResponse<Void> removeByIds(
            @EcmaSafeId @PathVariable Long spaceId,
            @RequestParam List<@EcmaSafeId Long> ids
    ) {
        authing.space().ensure(SpaceAccess.MANAGE_SETTINGS, spaceId);
        repo.removeByIds(spaceId, ids);
        return ok();
    }

    @Permissions.BasicUser
    @Operation(description = "Searches project space member.")
    @PostMapping("/search")
    public IResponse<Page<ProjectSpaceMemberVO>> search(
            @EcmaSafeId @PathVariable Long spaceId,
            Pagination page,
            @RequestBody @Valid ProjectSpaceMemberFilter form
    ) {
        authing.space().ensure(SpaceAccess.VIEW, spaceId);
        return ok(
                assembler.vo(repo.search(spaceId, page, form))
        );
    }
}
