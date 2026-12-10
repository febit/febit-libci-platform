/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.api;

import org.febit.lang.protocol.IBasicApi;
import org.febit.lang.protocol.IResponse;
import org.febit.lang.protocol.Pagination;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

import org.febit.libci.platform.common.auth.Permissions;
import org.febit.libci.platform.common.domain.access.PipelineAccess;
import org.febit.libci.platform.common.validation.EcmaSafeId;
import org.febit.libci.platform.common.web.JsonApiMapping;
import org.febit.libci.platform.console.assembler.PipelineAssembler;
import org.febit.libci.platform.console.auth.ProjectAuthing;
import org.febit.libci.platform.console.model.pipeline.PipelineFilter;
import org.febit.libci.platform.console.model.pipeline.PipelineStatsVO;
import org.febit.libci.platform.console.model.pipeline.PipelineVO;
import org.febit.libci.platform.console.repository.PipelineRepo;
import org.febit.libci.platform.console.util.PageUtils;
import org.febit.libci.platform.jmodel.table.TPipeline;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.jspecify.annotations.Nullable;

import java.util.List;

import static org.febit.lang.util.Defaults.nvl;

@Tag(name = "Pipelines")
@JsonApiMapping(
        "/api/v1/projects/{projectId}/pipelines"
)
@lombok.RequiredArgsConstructor
public class ProjectPipelineApi implements IBasicApi {

    private final ProjectAuthing authing;
    private final PipelineRepo repo;
    private final PipelineAssembler assembler;

    @Permissions.BasicUser
    @Operation(description = "Lists project pipeline.")
    @PostMapping("/list")
    public IResponse<List<PipelineVO>> list(
            @EcmaSafeId @PathVariable Long projectId,
            @Parameter(
                    description = "Rows to return; omitted means the latest page, out-of-range values are clamped"
            )
            @Nullable @RequestParam(required = false) Integer limit,
            @RequestBody @Valid PipelineFilter filter
    ) {
        authing.project().ensure(PipelineAccess.VIEW, projectId);
        filter.setProjectId(projectId);

        var pagination = Pagination.builder(1, PageUtils.clampSize(nvl(limit, PageUtils.MAX_PAGE_SIZE)))
                .desc(TPipeline.Columns.IID)
                .build();

        var page = repo.search(pagination, filter);
        return ok(assembler.vo(page.getRows()));
    }

    @Permissions.BasicUser
    @Operation(description = "Returns project pipeline stats.")
    @GetMapping("/stats")
    public IResponse<PipelineStatsVO> stats(
            @EcmaSafeId @PathVariable Long projectId,
            @Nullable @RequestParam(required = false) List<@EcmaSafeId Long> gitRepoIds
    ) {
        authing.project().ensure(PipelineAccess.VIEW, projectId);
        var repoIds = gitRepoIds != null && !gitRepoIds.isEmpty() ? gitRepoIds : null;
        return ok(assembler.statsVO(
            repo.statusCounts(projectId, repoIds)
        ));
    }

}
