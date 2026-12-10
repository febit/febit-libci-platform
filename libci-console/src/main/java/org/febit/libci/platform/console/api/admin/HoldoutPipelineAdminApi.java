/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.api.admin;

import org.febit.lang.protocol.IBasicApi;
import org.febit.lang.protocol.IResponse;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import org.febit.libci.platform.common.auth.Permissions;
import org.febit.libci.platform.common.validation.EcmaSafeId;
import org.febit.libci.platform.common.web.JsonApiMapping;
import org.febit.libci.platform.console.assembler.PipelineAssembler;
import org.febit.libci.platform.console.model.KeysetPage;
import org.febit.libci.platform.console.model.pipeline.HoldoutPipelineVO;
import org.febit.libci.platform.console.service.HoldoutPipelineService;
import org.febit.libci.platform.console.util.PageUtils;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

@Tag(name = "Admin / Holdout Pipelines")
@Validated
@lombok.RequiredArgsConstructor
@JsonApiMapping("/api/v1/admin/holdout-pipelines")
public class HoldoutPipelineAdminApi implements IBasicApi {

    private final HoldoutPipelineService service;
    private final PipelineAssembler pipelineAssembler;

    @Permissions.Admin
    @Permissions.Maintenance
    @Operation(description = "Lists holdout pipelines.")
    @GetMapping
    public IResponse<KeysetPage<HoldoutPipelineVO, String>> list(
            @Nullable @Size(max = 255) @RequestParam(required = false) String after,
            @RequestParam(defaultValue = "50") int size
    ) {
        var source = service.page(after, PageUtils.clampSize(size));
        return IResponse.ok(pipelineAssembler.vo(source));
    }

    @Permissions.Admin
    @Permissions.Maintenance
    @Operation(description = "Re-creates the workflow holdout marker for a pipeline whose state drifted.")
    @PostMapping("/{pipelineId}/sync")
    public IResponse<Void> sync(
            @EcmaSafeId @PathVariable Long pipelineId
    ) {
        return service.sync(pipelineId);
    }

    @Permissions.Admin
    @Permissions.Maintenance
    @Operation(description = "Deletes the workflow holdout marker for a pipeline.")
    @DeleteMapping("/{pipelineId}")
    public IResponse<Void> deleteById(
            @EcmaSafeId @PathVariable Long pipelineId
    ) {
        service.delete(pipelineId);
        return IResponse.ok();
    }
}
