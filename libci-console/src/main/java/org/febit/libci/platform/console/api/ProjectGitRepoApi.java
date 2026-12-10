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
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import org.febit.libci.platform.common.auth.Permissions;
import org.febit.libci.platform.common.domain.access.ProjectAccess;
import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.common.validation.EcmaSafeId;
import org.febit.libci.platform.common.web.JsonApiMapping;
import org.febit.libci.platform.console.assembler.GitRepoAssembler;
import org.febit.libci.platform.console.assembler.GitRepoStarAssembler;
import org.febit.libci.platform.console.auth.ProjectAuthing;
import org.febit.libci.platform.console.model.git.GitRepoFilter;
import org.febit.libci.platform.console.model.git.GitRepoVO;
import org.febit.libci.platform.console.model.lite.GitRepoLiteVO;
import org.febit.libci.platform.console.repository.GitRepoRepo;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import java.util.List;

@Tag(name = "Git Repos")
@JsonApiMapping({
        "/api/v1/projects/{projectId}/git-repos"
})
@lombok.RequiredArgsConstructor
public class ProjectGitRepoApi implements IBasicApi {

    private final ProjectAuthing authing;
    private final GitRepoRepo repo;
    private final AppAuth auth;
    private final GitRepoAssembler repoAssembler;
    private final GitRepoStarAssembler starAssembler;

    @Permissions.BasicUser
    @Operation(description = "Lists project git repo.")
    @PostMapping("/list")
    public IResponse<List<GitRepoLiteVO>> list(
            @EcmaSafeId @PathVariable Long projectId,
            @RequestBody @Valid GitRepoFilter form
    ) {
        authing.project().ensure(ProjectAccess.VIEW, projectId);
        form.setProjectId(projectId);
        form.setAccessBy(auth.sid());
        return ok(repoAssembler.liteVO(
            repo.list(form)
        ));
    }

    @Permissions.BasicUser
    @Operation(description = "Searches project git repo.")
    @PostMapping("/search")
    @ApiResponse(responseCode = "403", description = "Access denied")
    public IResponse<Page<GitRepoVO>> search(
            @EcmaSafeId @PathVariable Long projectId,
            Pagination page,
            @RequestBody @Valid GitRepoFilter form
    ) {
        authing.project().ensure(ProjectAccess.VIEW, projectId);
        form.setProjectId(projectId);
        form.setAccessBy(auth.sid());
        var result = repoAssembler.vo(repo.search(page, form));
        starAssembler.fillAll(result.getRows());
        return ok(result);
    }

}
