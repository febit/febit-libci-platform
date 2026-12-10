/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.api.admin;

import org.febit.lang.protocol.IBasicApi;
import org.febit.lang.protocol.IResponse;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

import org.febit.libci.platform.common.auth.Permissions;
import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.common.validation.EcmaSafeId;
import org.febit.libci.platform.common.web.JsonApiMapping;
import org.febit.libci.platform.console.assembler.PipelineAssembler;
import org.febit.libci.platform.console.model.KeysetPage;
import org.febit.libci.platform.console.model.pipeline.PipelineAdminFilter;
import org.febit.libci.platform.console.model.pipeline.PipelineAdminVO;
import org.febit.libci.platform.console.repository.PipelineRepo;
import org.febit.libci.platform.console.service.PipelineCommandService;
import org.febit.libci.platform.console.util.PageUtils;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@Tag(name = "Admin / Pipelines")
@Validated
@JsonApiMapping("/api/v1/admin/pipelines")
@lombok.RequiredArgsConstructor
public class PipelineAdminApi implements IBasicApi {

    private final PipelineRepo repo;
    private final PipelineAssembler assembler;

    private final PipelineCommandService commands;

    @Permissions.Admin
    @Permissions.Maintenance
    @Operation(description = "Advances a pipeline.")
    @PostMapping("/{pipelineId}/advance")
    public IResponse<Void> advance(
            @EcmaSafeId @PathVariable Long pipelineId
    ) {
        return commands.advance(pipelineId);
    }

    @Permissions.Admin
    @Permissions.Maintenance
    @Operation(description = "Cancels a pipeline across projects.")
    @PostMapping("/{pipelineId}/cancel")
    public IResponse<Void> cancel(
            @EcmaSafeId @PathVariable Long pipelineId
    ) {
        return commands.adminCancel(pipelineId);
    }

    @Permissions.Admin
    @Permissions.Maintenance
    @Operation(description = "Force-cancels a pipeline whose runtime state is missing.")
    @PostMapping("/{pipelineId}/cancel-orphan")
    public IResponse<Void> cancelOrphan(
            @EcmaSafeId @PathVariable Long pipelineId
    ) {
        return commands.adminCancelOrphan(pipelineId);
    }

    @Permissions.Admin
    @Permissions.Maintenance
    @Operation(description = "Reruns a pipeline across projects.")
    @PostMapping("/{pipelineId}/rerun")
    public IResponse<PipelineStub> rerun(
            @EcmaSafeId @PathVariable Long pipelineId
    ) {
        return commands.adminRerun(pipelineId);
    }

    @Permissions.Admin
    @Permissions.Maintenance
    @Operation(description = "Searches pipelines across all projects.")
    @PostMapping("/search")
    public IResponse<KeysetPage<PipelineAdminVO, Long>> search(
            @RequestParam(defaultValue = "50") int size,
            @RequestBody @Valid PipelineAdminFilter filter
    ) {
        return ok(assembler.adminVO(repo.search(PageUtils.clampSize(size), filter)));
    }
}
