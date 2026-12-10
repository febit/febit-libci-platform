/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.api.admin;

import org.febit.lang.protocol.IBasicApi;
import org.febit.lang.protocol.IResponse;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;

import org.febit.libci.platform.common.auth.Permissions;
import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.common.domain.auth.RunnerTokenVO;
import org.febit.libci.platform.common.validation.EcmaSafeId;
import org.febit.libci.platform.common.web.JsonApiMapping;
import org.febit.libci.platform.console.assembler.RunnerAssembler;
import org.febit.libci.platform.console.model.runner.RunnerBasicUpdateForm;
import org.febit.libci.platform.console.model.runner.RunnerBasicVO;
import org.febit.libci.platform.console.model.runner.RunnerCreateForm;
import org.febit.libci.platform.console.model.runner.RunnerMaintenanceForm;
import org.febit.libci.platform.console.model.runner.RunnerMaintenanceVO;
import org.febit.libci.platform.console.model.runner.RunnerVO;
import org.febit.libci.platform.console.model.runner.ScopedRunnerStub;
import org.febit.libci.platform.console.repository.RunnerRepo;
import org.febit.libci.platform.console.service.RunnerTokenService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Tag(name = "Admin / System Runners")
@JsonApiMapping({
        "/api/v1/admin/system/runners"
})
@lombok.RequiredArgsConstructor
public class SystemRunnerAdminApi implements IBasicApi {

    // RunnerRepo.create() ignores the stub id; a system runner has no owner id to supply at creation time.
    private static final Long NEW_SYSTEM_RUNNER_ID = -1L;

    private final AppAuth auth;
    private final RunnerRepo repo;
    private final RunnerAssembler assembler;
    private final RunnerTokenService tokenService;

    @Operation(description = "Rotates the runner token; the previous generation stops working immediately.")
    @PostMapping("/{id}/token/rotate")
    @Permissions.Admin
    @Permissions.Maintenance
    public IResponse<RunnerTokenVO> rotateToken(
            @EcmaSafeId @PathVariable Long id
    ) {
        var rotated = tokenService.rotate(ScopedRunnerStub.ofSystem(id));
        log.info("[Admin] Runner token renewed id={} by={}", id, auth.identifier());
        return ok(rotated);
    }

    @Operation(description = "Creates a system runner.")
    @PostMapping("")
    @Permissions.Admin
    @Permissions.Maintenance
    public IResponse<RunnerVO> create(
            @RequestBody @Valid RunnerCreateForm form
    ) {
        var created = repo.create(ScopedRunnerStub.ofSystem(NEW_SYSTEM_RUNNER_ID), form);
        log.info("[Admin] Runner created id={} by={}", created.getId(), auth.identifier());
        return ok(assembler.vo(created));
    }

    @Operation(description = "Updates a system runner's basic info.")
    @PutMapping("/{id}/basic")
    @Permissions.Admin
    @Permissions.Maintenance
    public IResponse<RunnerBasicVO> updateBasic(
            @EcmaSafeId @PathVariable Long id,
            @RequestBody @Valid RunnerBasicUpdateForm form
    ) {
        repo.updateBasic(ScopedRunnerStub.ofSystem(id), form);
        var updated = repo.systemView().require(id);
        log.info("[Admin] Runner basic updated id={} by={}", id, auth.identifier());
        return ok(
                assembler.basicVO(updated)
        );
    }

    @Operation(description = "Updates a system runner's maintenance settings.")
    @PatchMapping("/{id}/maintenance")
    @Permissions.Admin
    @Permissions.Maintenance
    public IResponse<RunnerMaintenanceVO> updateMaintenance(
            @EcmaSafeId @PathVariable Long id,
            @RequestBody @Valid RunnerMaintenanceForm form
    ) {
        repo.updateMaintenance(ScopedRunnerStub.ofSystem(id), form);
        var updated = repo.systemView().require(id);
        log.info("[Admin] Runner maintenance updated id={} by={}", id, auth.identifier());
        return ok(
                assembler.maintenanceVO(updated)
        );
    }

    @Operation(description = "Soft-deletes the runner by id, deregisters it and revokes its credentials.")
    @DeleteMapping("/{id}")
    @Permissions.Admin
    public IResponse<Void> deleteById(
            @EcmaSafeId @PathVariable Long id
    ) {
        repo.systemView().require(id);
        repo.deleteById(id);
        log.info("[Admin] Runner deleted id={} by={}", id, auth.identifier());
        return ok();
    }
}
