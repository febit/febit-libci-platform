/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.api.admin;

import org.febit.boot.util.Errors;
import org.febit.lang.protocol.IBasicApi;
import org.febit.lang.protocol.IResponse;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

import org.febit.libci.platform.common.auth.Permissions;
import org.febit.libci.platform.common.domain.stub.JobAttemptStub;
import org.febit.libci.platform.common.validation.EcmaSafeId;
import org.febit.libci.platform.common.web.JsonApiMapping;
import org.febit.libci.platform.console.assembler.JobArtifactAssembler;
import org.febit.libci.platform.console.assembler.JobAssembler;
import org.febit.libci.platform.console.assembler.JobAttemptAssembler;
import org.febit.libci.platform.console.assembler.JobPlanAssembler;
import org.febit.libci.platform.console.model.KeysetPage;
import org.febit.libci.platform.console.model.artifact.JobArtifactVO;
import org.febit.libci.platform.console.model.job.JobAdminFilter;
import org.febit.libci.platform.console.model.job.JobAdminVO;
import org.febit.libci.platform.console.model.job.JobPlanVO;
import org.febit.libci.platform.console.model.job.JobVarVO;
import org.febit.libci.platform.console.model.lite.JobAttemptLiteVO;
import org.febit.libci.platform.console.realtime.trace.JobTraceService;
import org.febit.libci.platform.console.realtime.trace.TracePage;
import org.febit.libci.platform.console.repository.JobArtifactRepo;
import org.febit.libci.platform.console.repository.JobAttemptRepo;
import org.febit.libci.platform.console.repository.JobPlanRepo;
import org.febit.libci.platform.console.repository.JobRepo;
import org.febit.libci.platform.console.service.JobManualService;
import org.febit.libci.platform.console.util.PageUtils;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

import java.util.List;

@Slf4j
@Tag(name = "Admin / Jobs")
@Validated
@lombok.RequiredArgsConstructor
@JsonApiMapping("/api/v1/admin/jobs")
public class JobAdminApi implements IBasicApi {

    private final JobRepo repo;
    private final JobAssembler assembler;
    private final JobManualService commands;
    private final JobTraceService traceService;
    private final JobArtifactRepo artifactRepo;
    private final JobArtifactAssembler artifactAssembler;
    private final JobPlanRepo jobPlanRepo;
    private final JobPlanAssembler jobPlanAssembler;
    private final JobAttemptRepo attemptRepo;
    private final JobAttemptAssembler attemptAssembler;

    @Permissions.Admin
    @Permissions.Maintenance
    @Operation(description = "Cancels a job attempt across projects.")
    @PostMapping("/{jobId}/attempts/{attempt}/cancel")
    public IResponse<Void> cancel(
            @EcmaSafeId @PathVariable Long jobId,
            @PathVariable Integer attempt
    ) {
        return commands.adminCancel(jobId, attempt);
    }

    @Permissions.Admin
    @Permissions.Maintenance
    @Operation(description = "Retries a job attempt across projects.")
    @PostMapping("/{jobId}/attempts/{attempt}/retry")
    public IResponse<JobAttemptStub> retry(
            @EcmaSafeId @PathVariable Long jobId,
            @PathVariable Integer attempt
    ) {
        return commands.adminRetry(jobId, attempt);
    }

    @Permissions.Admin
    @Permissions.Maintenance
    @Operation(description = "Pages a job trace across projects.")
    @GetMapping("/{jobId}/attempts/{attempt}/trace")
    public IResponse<TracePage> trace(
            @EcmaSafeId @PathVariable Long jobId,
            @PathVariable Integer attempt,
            @Nullable @RequestParam(required = false) Long before,
            @Nullable @RequestParam(required = false) Long after,
            @RequestParam(defaultValue = JobTraceService.DEFAULT_LIMIT) int limit
    ) {
        if (before != null && after != null) {
            return Errors.ILLEGAL_ARG.response(JobTraceService.BEFORE_AFTER_EXCLUSIVE);
        }
        var capped = JobTraceService.clampLimit(limit);
        log.debug(
                "[Api] Admin trace page jobId={} attempt={} before={} after={} limit={}",
                jobId, attempt, before, after, capped
        );
        return ok(traceService.page(jobId, attempt, before, after, capped));
    }

    @Permissions.Admin
    @Permissions.Maintenance
    @Operation(description = "Lists job artifacts across projects.")
    @GetMapping("/{jobId}/attempts/{attempt}/artifacts")
    public IResponse<List<JobArtifactVO>> artifacts(
            @EcmaSafeId @PathVariable Long jobId,
            @PathVariable Integer attempt
    ) {
        return ok(artifactAssembler.vo(artifactRepo.listByJobIdAndAttempt(jobId, attempt)));
    }

    @Permissions.Admin
    @Permissions.Maintenance
    @Operation(description = "Returns a job plan across projects.")
    @GetMapping("/{jobId}/plan")
    public IResponse<JobPlanVO> plan(
            @EcmaSafeId @PathVariable Long jobId
    ) {
        return ok(jobPlanAssembler.vo(jobPlanRepo.requireByJobId(jobId)));
    }

    @Permissions.Admin
    @Permissions.Maintenance
    @Operation(description = "Lists job vars across projects.")
    @GetMapping("/{jobId}/vars")
    public IResponse<List<JobVarVO>> vars(
            @EcmaSafeId @PathVariable Long jobId
    ) {
        return ok(jobPlanAssembler.varsVO(jobPlanRepo.listVarsByJobId(jobId)));
    }

    @Permissions.Admin
    @Permissions.Maintenance
    @Operation(description = "Lists job attempts across projects.")
    @GetMapping("/{jobId}/attempts")
    public IResponse<List<JobAttemptLiteVO>> listAttempts(
            @EcmaSafeId @PathVariable Long jobId
    ) {
        return ok(attemptAssembler.liteVO(attemptRepo.listByJobId(jobId)));
    }

    @Permissions.Admin
    @Permissions.Maintenance
    @Operation(description = "Searches jobs across all projects.")
    @PostMapping("/search")
    public IResponse<KeysetPage<JobAdminVO, Long>> search(
            @RequestParam(defaultValue = "50") int size,
            @RequestBody @Valid JobAdminFilter filter
    ) {
        return ok(assembler.adminVO(repo.search(PageUtils.clampSize(size), filter)));
    }
}
