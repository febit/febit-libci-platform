/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.api;

import org.febit.lang.protocol.IBasicApi;
import org.febit.lang.protocol.IResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import org.febit.libci.platform.common.auth.Permissions;
import org.febit.libci.platform.common.domain.stub.RunnerStub;
import org.febit.libci.platform.common.web.JsonApiMapping;
import org.febit.libci.platform.workflow.store.RunnerStore;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@Tag(name = "Workflow Runners")
@JsonApiMapping("/api/v1/workflow/runners")
@lombok.RequiredArgsConstructor
public class RunnerApi implements IBasicApi {

    private final RunnerStore runnerStore;

    @Permissions.Internal
    @Operation(description = "Returns runner alive.")
    @GetMapping("/{id}/alive")
    public IResponse<Boolean> alive(
            @PathVariable Long id
    ) {
        return ok(runnerStore.heartbeat().isAlive(RunnerStub.of(id)));
    }

    @Permissions.Internal
    @Operation(description = "Touches runner heartbeat.")
    @PostMapping("/{id}/heartbeat")
    public IResponse<Void> heartbeat(
            @PathVariable Long id
    ) {
        runnerStore.heartbeat().touch(RunnerStub.of(id));
        return IResponse.ok();
    }

    @Permissions.Internal
    @Operation(description = "Stops runner.")
    @PostMapping("/{id}/stop")
    public IResponse<Void> stop(
            @PathVariable Long id
    ) {
        runnerStore.heartbeat().stop(RunnerStub.of(id));
        return IResponse.ok();
    }
}
