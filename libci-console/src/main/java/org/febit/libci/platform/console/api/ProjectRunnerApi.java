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
import org.febit.libci.platform.console.repository.RunnerRepo;
import org.febit.libci.platform.console.service.RunnerTokenService;
import org.febit.libci.platform.console.service.StateService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import java.util.List;

@Tag(name = "Project Runners")
@JsonApiMapping({
        "/api/v1/projects/{projectId}/runners"
})
@lombok.RequiredArgsConstructor
public class ProjectRunnerApi implements IBasicApi {

    private final RunnerRepo repo;
    private final RunnerAssembler assembler;
    private final RunnerTokenService tokenService;
    private final ProjectAuthing authing;
    private final StateService stateService;

    @Operation(description = "Returns project runner by id.")
    @GetMapping("/{id}")
    @Permissions.BasicUser
    public IResponse<RunnerVO> getById(
            @EcmaSafeId @PathVariable Long projectId,
            @EcmaSafeId @PathVariable Long id
    ) {
        var stub = ScopedRunnerStub.ofProject(projectId, id);
        authing.runners().ensure(RunnerAccess.VIEW, stub);
        return ok(assembler.vo(
                repo.projectView().require(projectId, id)
        ));
    }

    @Operation(description = "Returns project runner state.")
    @GetMapping("/{id}/state")
    @Permissions.BasicUser
    public IResponse<RunnerStateVO> state(
            @EcmaSafeId @PathVariable Long projectId,
            @EcmaSafeId @PathVariable Long id
    ) {
        var stub = ScopedRunnerStub.ofProject(projectId, id);
        authing.runners().ensure(RunnerAccess.VIEW, stub);
        repo.projectView().check(projectId, id);
        return ok(
                stateService.runner(id)
        );
    }

    @Operation(description = "Rotates the runner token; the previous generation stops working immediately.")
    @PostMapping("/{id}/token/rotate")
    @Permissions.BasicUser
    public IResponse<RunnerTokenVO> rotateToken(
            @EcmaSafeId @PathVariable Long projectId,
            @EcmaSafeId @PathVariable Long id
    ) {
        var stub = ScopedRunnerStub.ofProject(projectId, id);
        authing.runners().ensure(RunnerAccess.MANAGE, stub);
        return ok(tokenService.rotate(stub));
    }

    @Operation(description = "Lists project runners.")
    @PostMapping("/list")
    @Permissions.BasicUser
    public IResponse<List<RunnerLiteVO>> list(
            @EcmaSafeId @PathVariable Long projectId,
            @RequestBody @Valid RunnerFilter form
    ) {
        authing.project().ensure(RunnerAccess.VIEW, projectId);
        form.setScope(RunnerScope.PROJECT);
        form.setProjectId(projectId);
        form.setGitRepoId(null);
        return ok(assembler.liteVO(
            repo.list(form)
        ));
    }

    @Operation(description = "Searches project runner.")
    @PostMapping("/search")
    @Permissions.BasicUser
    public IResponse<Page<RunnerVO>> search(
            @EcmaSafeId @PathVariable Long projectId,
            Pagination page,
            @RequestBody @Valid RunnerFilter form
    ) {
        authing.project().ensure(RunnerAccess.VIEW, projectId);
        form.setScope(RunnerScope.PROJECT);
        form.setProjectId(projectId);
        form.setGitRepoId(null);
        return ok(assembler.vo(repo.search(page, form)));
    }

    @Operation(description = "Creates project runner.")
    @PostMapping("")
    @Permissions.BasicUser
    public IResponse<RunnerVO> create(
            @EcmaSafeId @PathVariable Long projectId,
            @RequestBody @Valid RunnerCreateForm form
    ) {
        authing.project().ensure(RunnerAccess.MANAGE, projectId);
        return ok(assembler.vo(
                repo.create(ScopedRunnerStub.ofProject(projectId, -1L), form)
        ));
    }

    @Operation(description = "Updates project runner basic.")
    @PutMapping("/{id}/basic")
    @Permissions.BasicUser
    public IResponse<RunnerBasicVO> updateBasic(
            @EcmaSafeId @PathVariable Long projectId,
            @EcmaSafeId @PathVariable Long id,
            @RequestBody @Valid RunnerBasicUpdateForm form
    ) {
        var stub = ScopedRunnerStub.ofProject(projectId, id);
        authing.runners().ensure(RunnerAccess.MANAGE, stub);
        repo.updateBasic(stub, form);
        return ok(
                assembler.basicVO(repo.projectView().require(projectId, id))
        );
    }

    @Operation(description = "Updates project runner maintenance settings.")
    @PatchMapping("/{id}/maintenance")
    @Permissions.BasicUser
    public IResponse<RunnerMaintenanceVO> updateMaintenance(
            @EcmaSafeId @PathVariable Long projectId,
            @EcmaSafeId @PathVariable Long id,
            @RequestBody @Valid RunnerMaintenanceForm form
    ) {
        var stub = ScopedRunnerStub.ofProject(projectId, id);
        authing.runners().ensure(RunnerAccess.MANAGE, stub);
        repo.updateMaintenance(stub, form);
        return ok(
                assembler.maintenanceVO(repo.projectView().require(projectId, id))
        );
    }

    @Operation(description = "Soft-deletes the runner by id, deregisters it and revokes its credentials.")
    @DeleteMapping("/{id}")
    @Permissions.BasicUser
    @ApiResponse(responseCode = "404", description = "Runner not found")
    public IResponse<Void> deleteById(
            @EcmaSafeId @PathVariable Long projectId,
            @EcmaSafeId @PathVariable Long id
    ) {
        var stub = ScopedRunnerStub.ofProject(projectId, id);
        authing.runners().ensure(RunnerAccess.MANAGE, stub);
        repo.projectView().require(projectId, id);
        repo.deleteById(id);
        return ok();
    }
}
