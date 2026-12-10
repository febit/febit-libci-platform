/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.api;

import org.febit.lang.protocol.IBasicApi;
import org.febit.lang.protocol.IResponse;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;

import org.febit.libci.platform.common.auth.Permissions;
import org.febit.libci.platform.common.domain.access.ProjectAccess;
import org.febit.libci.platform.common.validation.EcmaSafeId;
import org.febit.libci.platform.common.web.JsonApiMapping;
import org.febit.libci.platform.console.auth.ProjectAuthing;
import org.febit.libci.platform.console.repository.ProjectStarRepo;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

@Tag(name = "Project Stars")
@JsonApiMapping({
        "/api/v1/projects/{projectId}"
})
@lombok.RequiredArgsConstructor
public class ProjectStarApi implements IBasicApi {

    private final ProjectAuthing authing;
    private final ProjectStarRepo repo;

    @Permissions.BasicUser
    @Operation(description = "Adds project star.")
    @PutMapping("/star")
    @ApiResponse(responseCode = "403", description = "Access denied")
    public IResponse<Void> add(@EcmaSafeId @PathVariable Long projectId) {
        authing.project().ensure(ProjectAccess.VIEW, projectId);
        repo.add(projectId);
        return ok();
    }

    @Permissions.BasicUser
    @Operation(description = "Removes project star.")
    @DeleteMapping("/star")
    public IResponse<Void> remove(@EcmaSafeId @PathVariable Long projectId) {
        authing.project().ensure(ProjectAccess.VIEW, projectId);
        repo.remove(projectId);
        return ok();
    }
}
