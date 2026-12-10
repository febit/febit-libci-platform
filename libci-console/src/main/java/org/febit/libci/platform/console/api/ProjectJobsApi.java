/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.api;

import org.febit.lang.protocol.IBasicApi;
import org.febit.lang.protocol.IResponse;
import org.febit.lang.protocol.Pagination;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

import org.febit.libci.platform.common.auth.Permissions;
import org.febit.libci.platform.common.domain.access.JobAccess;
import org.febit.libci.platform.common.validation.EcmaSafeId;
import org.febit.libci.platform.common.web.JsonApiMapping;
import org.febit.libci.platform.console.assembler.JobAssembler;
import org.febit.libci.platform.console.auth.ProjectAuthing;
import org.febit.libci.platform.console.model.job.JobFilter;
import org.febit.libci.platform.console.model.job.JobVO;
import org.febit.libci.platform.console.repository.JobRepo;
import org.febit.libci.platform.console.util.PageUtils;
import org.febit.libci.platform.jmodel.table.TJob;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.jspecify.annotations.Nullable;

import java.util.List;

import static org.febit.lang.util.Defaults.nvl;

@Tag(name = "Jobs")
@JsonApiMapping(
        "/api/v1/projects/{projectId}/jobs"
)
@lombok.RequiredArgsConstructor
public class ProjectJobsApi implements IBasicApi {

    private final ProjectAuthing authing;
    private final JobRepo repo;
    private final JobAssembler assembler;

    @Permissions.BasicUser
    @Operation(description = "Lists project jobs.")
    @PostMapping("/list")
    public IResponse<List<JobVO>> list(
            @EcmaSafeId @PathVariable Long projectId,
            @Parameter(
                    description = "Rows to return; omitted means the latest page, out-of-range values are clamped"
            )
            @Nullable @RequestParam(required = false) Integer limit,
            @RequestBody @Valid JobFilter filter
    ) {
        authing.project().ensure(JobAccess.VIEW, projectId);
        filter.setProjectId(projectId);

        var pagination = Pagination.builder(1, PageUtils.clampSize(nvl(limit, PageUtils.MAX_PAGE_SIZE)))
                .desc(TJob.Columns.ID)
                .build();

        var page = repo.search(pagination, filter);
        return ok(assembler.vo(
            page.getRows()
        ));
    }

}
