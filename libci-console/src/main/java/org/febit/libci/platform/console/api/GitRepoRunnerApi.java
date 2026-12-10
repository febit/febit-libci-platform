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
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;

import org.febit.libci.platform.common.auth.Permissions;
import org.febit.libci.platform.common.domain.access.GitRepoAccess;
import org.febit.libci.platform.common.domain.access.RunnerAccess;
import org.febit.libci.platform.common.domain.auth.RunnerTokenVO;
import org.febit.libci.platform.common.domain.runner.RunnerScope;
import org.febit.libci.platform.common.validation.EcmaSafeId;
import org.febit.libci.platform.common.web.JsonApiMapping;
import org.febit.libci.platform.console.assembler.RunnerAssembler;
import org.febit.libci.platform.console.auth.ProjectAuthing;
import org.febit.libci.platform.console.model.lite.RunnerLiteVO;
import org.febit.libci.platform.console.model.runner.RunnerBasicUpdateForm;
import org.febit.libci.platform.console.model.runner.RunnerBasicVO;
import org.febit.libci.platform.console.model.runner.RunnerCreateForm;
import org.febit.libci.platform.console.model.runner.RunnerFilter;
import org.febit.libci.platform.console.model.runner.RunnerMaintenanceForm;
import org.febit.libci.platform.console.model.runner.RunnerMaintenanceVO;
import org.febit.libci.platform.console.model.runner.RunnerStateVO;
import org.febit.libci.platform.console.model.runner.RunnerVO;
import org.febit.libci.platform.console.model.runner.ScopedRunnerStub;
import org.febit.libci.platform.console.repository.GitRepoRepo;
import org.febit.libci.platform.console.repository.RunnerRepo;
import org.febit.libci.platform.console.service.RunnerTokenService;
import org.febit.libci.platform.console.service.StateService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import java.util.List;

@Tag(name = "Git Repo Runners")
@JsonApiMapping({
        "/api/v1/git-repos/{repoId}/runners"
})
@lombok.RequiredArgsConstructor
public class GitRepoRunnerApi implements IBasicApi {

    private final RunnerRepo repo;
    private final RunnerAssembler assembler;
    private final RunnerTokenService tokenService;
    private final ProjectAuthing authing;
    private final StateService stateService;
    private final GitRepoRepo gitRepoRepo;

    @Operation(description = "Returns git repo runner by id.")
    @GetMapping("/{id}")
    @Permissions.BasicUser
    public IResponse<RunnerVO> getById(
            @EcmaSafeId @PathVariable Long repoId,
            @EcmaSafeId @PathVariable Long id
    ) {
        var stub = ScopedRunnerStub.ofGitRepo(repoId, id);
        authing.runners().ensure(RunnerAccess.VIEW, stub);
        return ok(assembler.vo(
                repo.gitRepoView().require(repoId, id)
        ));
    }

    @Operation(description = "Returns git repo runner state.")
    @GetMapping("/{id}/state")
    @Permissions.BasicUser
    public IResponse<RunnerStateVO> state(
            @EcmaSafeId @PathVariable Long repoId,
            @EcmaSafeId @PathVariable Long id
    ) {
        var stub = ScopedRunnerStub.ofGitRepo(repoId, id);
        authing.runners().ensure(RunnerAccess.VIEW, stub);
        repo.gitRepoView().check(repoId, id);
        return ok(
                stateService.runner(id)
        );
    }

    @Operation(description = "Rotates the runner token; the previous generation stops working immediately.")
    @PostMapping("/{id}/token/rotate")
    @Permissions.BasicUser
    public IResponse<RunnerTokenVO> rotateToken(
            @EcmaSafeId @PathVariable Long repoId,
            @EcmaSafeId @PathVariable Long id
    ) {
        var stub = ScopedRunnerStub.ofGitRepo(repoId, id);
        authing.runners().ensure(RunnerAccess.MANAGE, stub);
        return ok(tokenService.rotate(stub));
    }

    @Operation(description = "Lists git repo runners.")
    @PostMapping("/list")
    @Permissions.BasicUser
    public IResponse<List<RunnerLiteVO>> list(
            @EcmaSafeId @PathVariable Long repoId,
            @RequestBody @Valid RunnerFilter form
    ) {
        authing.gitRepos().ensure(RunnerAccess.VIEW, repoId);
        form.setScope(RunnerScope.GIT_REPO);
        form.setProjectId(null);
        form.setGitRepoId(repoId);
        return ok(assembler.liteVO(
            repo.list(form)
        ));
    }

    @Operation(description = "Searches git repo runner.")
    @PostMapping("/search")
    @Permissions.BasicUser
    public IResponse<Page<RunnerVO>> search(
            @EcmaSafeId @PathVariable Long repoId,
            Pagination page,
            @RequestBody @Valid RunnerFilter form
    ) {
        authing.gitRepos().ensure(RunnerAccess.VIEW, repoId);
        form.setScope(RunnerScope.GIT_REPO);
        form.setProjectId(null);
        form.setGitRepoId(repoId);
        return ok(assembler.vo(repo.search(page, form)));
    }

    @Operation(description = "Creates git repo runner.")
    @PostMapping("")
    @Permissions.BasicUser
    public IResponse<RunnerVO> create(
            @EcmaSafeId @PathVariable Long repoId,
            @RequestBody @Valid RunnerCreateForm form
    ) {
        authing.gitRepos().ensure(RunnerAccess.MANAGE, repoId);
        return ok(assembler.vo(
                repo.create(ScopedRunnerStub.ofGitRepo(repoId, -1L), form)
        ));
    }

    @Operation(description = "Updates git repo runner basic.")
    @PutMapping("/{id}/basic")
    @Permissions.BasicUser
    public IResponse<RunnerBasicVO> updateBasic(
            @EcmaSafeId @PathVariable Long repoId,
            @EcmaSafeId @PathVariable Long id,
            @RequestBody @Valid RunnerBasicUpdateForm form
    ) {
        var stub = ScopedRunnerStub.ofGitRepo(repoId, id);
        authing.runners().ensure(RunnerAccess.MANAGE, stub);
        repo.updateBasic(stub, form);
        return ok(
                assembler.basicVO(repo.gitRepoView().require(repoId, id))
        );
    }

    @Operation(description = "Updates git repo runner maintenance settings.")
    @PatchMapping("/{id}/maintenance")
    @Permissions.BasicUser
    public IResponse<RunnerMaintenanceVO> updateMaintenance(
            @EcmaSafeId @PathVariable Long repoId,
            @EcmaSafeId @PathVariable Long id,
            @RequestBody @Valid RunnerMaintenanceForm form
    ) {
        var stub = ScopedRunnerStub.ofGitRepo(repoId, id);
        authing.runners().ensure(RunnerAccess.MANAGE, stub);
        repo.updateMaintenance(stub, form);
        return ok(
                assembler.maintenanceVO(repo.gitRepoView().require(repoId, id))
        );
    }

    @Operation(description = "Soft-deletes the runner by id, deregisters it and revokes its credentials.")
    @DeleteMapping("/{id}")
    @Permissions.BasicUser
    @ApiResponse(responseCode = "404", description = "Runner not found")
    public IResponse<Void> deleteById(
            @EcmaSafeId @PathVariable Long repoId,
            @EcmaSafeId @PathVariable Long id
    ) {
        var stub = ScopedRunnerStub.ofGitRepo(repoId, id);
        authing.runners().ensure(RunnerAccess.MANAGE, stub);
        repo.gitRepoView().require(repoId, id);
        repo.deleteById(id);
        return ok();
    }

    @Operation(description = "Deregisters every runner bound to a git repo and revokes their credentials; repeated calls are safe.")
    @PostMapping("/deregister")
    @Permissions.BasicUser
    public IResponse<Void> deregister(
            @EcmaSafeId @PathVariable Long repoId
    ) {
        authing.gitRepos().ensure(GitRepoAccess.MANAGE_INTEGRATION, repoId);
        gitRepoRepo.require(repoId);
        repo.deregisterByRepoIds(List.of(repoId));
        return ok();
    }
}
