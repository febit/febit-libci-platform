/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.api.admin;

import org.febit.lang.protocol.IBasicApi;
import org.febit.lang.protocol.IResponse;
import org.springframework.web.bind.annotation.GetMapping;

import org.febit.libci.platform.common.auth.Permissions;
import org.febit.libci.platform.common.web.JsonApiMapping;
import org.febit.libci.platform.console.model.overview.AdminOverviewCountsVO;
import org.febit.libci.platform.console.model.overview.AdminOverviewRunnerMaintenanceVO;
import org.febit.libci.platform.console.model.pipeline.HoldoutPipelineVO;
import org.febit.libci.platform.console.service.admin.AdminOverviewService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import java.util.List;

@Tag(name = "Admin / Overview")
@JsonApiMapping("/api/v1/admin/overview")
@lombok.RequiredArgsConstructor
public class AdminOverviewApi implements IBasicApi {

    private final AdminOverviewService service;

    @Operation(description = "Counts overview resources.")
    @GetMapping("/counts")
    @Permissions.Admin
    @Permissions.Maintenance
    public IResponse<AdminOverviewCountsVO> counts() {
        return ok(service.counts());
    }

    @Operation(description = "Returns runner maintenance counts for the overview.")
    @GetMapping("/runner-maintenance")
    @Permissions.Admin
    @Permissions.Maintenance
    public IResponse<AdminOverviewRunnerMaintenanceVO> runnerMaintenance() {
        return ok(service.runnerMaintenance());
    }

    @Operation(description = "Returns recent holdout pipelines for the overview.")
    @GetMapping("/holdout-pipelines")
    @Permissions.Admin
    @Permissions.Maintenance
    public IResponse<List<HoldoutPipelineVO>> holdoutPipelines() {
        return ok(service.holdouts());
    }
}
