/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.api;

import org.febit.lang.protocol.IBasicApi;
import org.febit.lang.protocol.IResponse;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;

import org.febit.libci.platform.common.auth.Permissions;
import org.febit.libci.platform.common.domain.pin.PinScene;
import org.febit.libci.platform.common.validation.EcmaSafeId;
import org.febit.libci.platform.common.web.JsonApiMapping;
import org.febit.libci.platform.console.assembler.GitRepoAssembler;
import org.febit.libci.platform.console.assembler.GitRepoStarAssembler;
import org.febit.libci.platform.console.assembler.ProjectAssembler;
import org.febit.libci.platform.console.model.git.GitRepoVO;
import org.febit.libci.platform.console.model.lite.ProjectLiteVO;
import org.febit.libci.platform.console.repository.PinRepo;
import org.febit.libci.platform.console.service.PinService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import java.util.List;

@Tag(name = "Pins")
@Validated
@JsonApiMapping({
        "/api/v1/pins"
})
@lombok.RequiredArgsConstructor
public class PinApi implements IBasicApi {

    private final PinRepo repo;
    private final PinService pinService;
    private final GitRepoAssembler gitRepoAssembler;
    private final ProjectAssembler projectAssembler;
    private final GitRepoStarAssembler starAssembler;

    @Permissions.BasicUser
    @Operation(description = "Sets dashboard project pins.")
    @PutMapping("/dashboard/projects")
    public IResponse<Void> setDashboardProjects(
            @RequestBody List<@EcmaSafeId Long> ids
    ) {
        pinService.putProjectIds(PinScene.dashboardProjectsKey(), ids);
        return ok();
    }

    @Permissions.BasicUser
    @Operation(description = "Returns pin dashboard projects.")
    @GetMapping("/dashboard/projects")
    public IResponse<List<ProjectLiteVO>> listDashboardProjects() {
        return ok(
                projectAssembler.liteVO(repo.listAsProjects(PinScene.dashboardProjectsKey()))
        );
    }

    @Permissions.BasicUser
    @Operation(description = "Sets project git repo pins.")
    @PutMapping("/projects/{id}/git-repos")
    public IResponse<Void> setProjectGitRepos(
            @EcmaSafeId @PathVariable("id") Long projectId,
            @RequestBody List<@EcmaSafeId Long> ids
    ) {
        pinService.putProjectGitRepoIds(projectId, ids);
        return ok();
    }

    @Permissions.BasicUser
    @Operation(description = "Returns pin project git repos.")
    @GetMapping("/projects/{id}/git-repos")
    public IResponse<List<GitRepoVO>> listProjectGitRepos(@EcmaSafeId @PathVariable("id") Long projectId) {
        var vos = gitRepoAssembler.vo(repo.listAsGitRepos(PinScene.projectGitReposKey(projectId)));
        starAssembler.fillAll(vos);
        return ok(vos);
    }

}
