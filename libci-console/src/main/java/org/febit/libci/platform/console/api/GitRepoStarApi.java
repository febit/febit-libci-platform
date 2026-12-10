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
import org.febit.libci.platform.common.domain.access.GitRepoAccess;
import org.febit.libci.platform.common.validation.EcmaSafeId;
import org.febit.libci.platform.common.web.JsonApiMapping;
import org.febit.libci.platform.console.auth.ProjectAuthing;
import org.febit.libci.platform.console.repository.GitRepoStarRepo;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;


@Tag(name = "Git Repo Stars")
@JsonApiMapping({
        "/api/v1/git-repos/{repoId}"
})
@lombok.RequiredArgsConstructor
public class GitRepoStarApi implements IBasicApi {

    private final ProjectAuthing authing;
    private final GitRepoStarRepo repo;

    @Permissions.BasicUser
    @Operation(description = "Adds git repo star.")
    @PutMapping("/star")
    @ApiResponse(responseCode = "403", description = "Access denied")
    public IResponse<Void> add(
            @EcmaSafeId @PathVariable Long repoId
    ) {
        authing.gitRepos().ensure(GitRepoAccess.VIEW, repoId);
        repo.add(repoId);
        return ok();
    }

    @Permissions.BasicUser
    @Operation(description = "Removes git repo star.")
    @DeleteMapping("/star")
    public IResponse<Void> remove(
            @EcmaSafeId @PathVariable Long repoId
    ) {
        authing.gitRepos().ensure(GitRepoAccess.VIEW, repoId);
        repo.remove(repoId);
        return ok();
    }
}
