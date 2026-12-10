/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.api;

import org.febit.boot.permission.AnonymousApi;
import org.febit.lang.protocol.IResponse;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import org.febit.libci.platform.common.auth.Permissions;
import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.common.web.JsonApiMapping;
import org.febit.libci.platform.runner.coordinator.model.runner.RunnerManagerUnregisterForm;
import org.febit.libci.platform.runner.coordinator.model.runner.RunnerUnregisterForm;
import org.febit.libci.platform.runner.coordinator.model.runner.RunnerVerifyForm;
import org.febit.libci.platform.runner.coordinator.model.runner.RunnerVerifyVO;
import org.febit.libci.platform.runner.coordinator.model.runner.TokenResetForm;
import org.febit.libci.platform.runner.coordinator.model.runner.TokenResetVO;
import org.febit.libci.platform.runner.coordinator.service.RunnerAuthing;
import org.febit.libci.platform.runner.coordinator.service.RunnerService;
import org.febit.libci.platform.runner.coordinator.util.IGitlabV4Api;
import org.febit.libci.platform.runner.coordinator.util.RunnerErrors;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@Tag(name = "Runners")
@JsonApiMapping({
        IGitlabV4Api.API_PREFIX + "runners"
})
@lombok.RequiredArgsConstructor
public class RunnerApi implements IGitlabV4Api {

    private final AppAuth auth;
    private final RunnerAuthing authing;
    private final RunnerService service;

    @AnonymousApi
    @Operation(description = "Registers runner.")
    @PostMapping
    @ApiResponse(
            responseCode = "410",
            description = "Registration tokens are not accepted; issue the runner token in the console"
    )
    public IResponse<Void> register() {
        return RunnerErrors.RUNNER_REGISTRATION_DISALLOWED.response(
                "Runner registration through registration tokens is disallowed: issue the token in the console instead"
        );
    }

    @Operation(
            description = "Self-service rotation: authenticates by the current token in the body, no auth header."
    )
    @AnonymousApi
    @PostMapping("/reset_authentication_token")
    @ApiResponse(responseCode = "201", description = "Token reset")
    public IResponse<TokenResetVO> resetToken(
            @RequestBody
            @Valid
            TokenResetForm form
    ) {
        var runner = authing.verifyToken(form.token());
        return created(
                service.resetToken(runner)
        );
    }

    @AnonymousApi
    @Operation(description = "Resets runner.")
    @PostMapping("/{id}/reset_authentication_token")
    @ApiResponse(responseCode = "501", description = "Unsupported; rotate the token in the console")
    public IResponse<Void> forceResetToken(
            @PathVariable Long id
    ) {
        return RunnerErrors.RUNNER_FORCE_RESET_UNSUPPORTED.response(
                "Force reset by id is not supported: id={0}, rotate the token in the console instead", id
        );
    }

    @Operation(description = "Verifies runner.")
    @PostMapping("/verify")
    @Permissions.Runner
    public IResponse<RunnerVerifyVO> verify(
            @RequestBody @Valid RunnerVerifyForm form
    ) {
        var runner = authing.compareWithToken(form.token());
        service.bindSystemId(runner, form.systemId());
        return ok(new RunnerVerifyVO(runner.id(), auth.expireAt()));
    }

    @Operation(description = "Unregisters runner by system id (unsupported).")
    @DeleteMapping("/managers")
    @ApiResponse(responseCode = "501", description = "Unregister by system_id is unsupported")
    @Permissions.Runner
    public IResponse<Void> unregisterManager(
            @RequestBody @Valid RunnerManagerUnregisterForm form
    ) {
        authing.compareWithToken(form.token());
        return RunnerErrors.RUNNER_MANAGER_UNSUPPORTED.response(
                "Unregister by system_id is not supported: system_id={0}", form.systemId()
        );
    }

    @Operation(description = "Unregisters runner by token.")
    @DeleteMapping("")
    @ApiResponse(responseCode = "204", description = "Runner unregistered")
    @Permissions.Runner
    public IResponse<Void> unregister(
            @RequestBody @Valid RunnerUnregisterForm form
    ) {
        service.unregister(authing.compareWithToken(form.token()));
        return ok204();
    }

    @Operation(description = "Returns runner router discovery.")
    @GetMapping("/router/discovery")
    @ApiResponse(responseCode = "501", description = "No Job Router; runners fall back to job request polling")
    @Permissions.Runner
    public IResponse<Void> routerDiscovery() {
        authing.verify();
        return RunnerErrors.RUNNER_JOB_ROUTER_UNSUPPORTED.response(
                "Job Router is not available: use the job request polling endpoint"
        );
    }

}
