/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.api;

import org.febit.lang.protocol.IBasicApi;
import org.febit.lang.protocol.IResponse;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import org.febit.libci.platform.common.auth.Permissions;
import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.common.web.JsonApiMapping;
import org.febit.libci.platform.workflow.cleanup.HoldoutSyncService;
import org.febit.libci.platform.workflow.contract.model.PipelinePage;
import org.febit.libci.platform.workflow.store.HoldoutStore;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

@Tag(name = "Workflow Holdouts")
@RestController
@JsonApiMapping("/api/v1/workflow/holdouts")
@lombok.RequiredArgsConstructor
public class HoldoutApi implements IBasicApi {

    private final HoldoutStore holdoutStore;
    private final HoldoutSyncService syncService;

    @Permissions.Internal
    @Operation(description = "Pages holdout.")
    @GetMapping
    public IResponse<PipelinePage> page(
            @Nullable
            @Size(max = 255)
            @RequestParam(required = false) String after,
            @RequestParam int size
    ) {
        return ok(holdoutStore.page(after, size));
    }

    @Permissions.Internal
    @Operation(description = "Counts holdout.")
    @GetMapping("/count")
    public IResponse<Long> count() {
        return ok(holdoutStore.countPipelines());
    }

    @Permissions.Internal
    @Operation(description = "Deletes holdout.")
    @DeleteMapping("/{pipelineId}")
    public IResponse<Void> delete(
            @PathVariable Long pipelineId
    ) {
        holdoutStore.delete(PipelineStub.of(pipelineId));
        return IResponse.ok();
    }

    @Permissions.Internal
    @Operation(description = "Syncs holdout.")
    @PostMapping("/{pipelineId}/sync")
    public IResponse<Void> sync(
            @PathVariable Long pipelineId
    ) {
        return syncService.sync(PipelineStub.of(pipelineId));
    }
}
