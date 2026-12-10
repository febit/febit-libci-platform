/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.api;

import org.febit.lang.protocol.IBasicApi;
import org.febit.lang.protocol.IResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;

import org.febit.libci.platform.common.auth.Permissions;
import org.febit.libci.platform.common.domain.access.JobAccess;
import org.febit.libci.platform.common.domain.stub.JobAttemptStub;
import org.febit.libci.platform.common.validation.EcmaSafeId;
import org.febit.libci.platform.common.web.JsonApiMapping;
import org.febit.libci.platform.console.assembler.JobAttemptAssembler;
import org.febit.libci.platform.console.auth.ProjectAuthing;
import org.febit.libci.platform.console.model.lite.JobAttemptLiteVO;
import org.febit.libci.platform.console.repository.JobAttemptRepo;
import org.febit.libci.platform.console.service.JobManualService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import java.util.List;

@Tag(name = "Job Attempts")
@JsonApiMapping("/api/v1/jobs/{jobId}/attempts")
@lombok.RequiredArgsConstructor
public class JobAttemptApi implements IBasicApi {

    private final ProjectAuthing authing;
    private final JobAttemptRepo attemptRepo;
    private final JobAttemptAssembler assembler;
    private final JobManualService manualService;

    @Permissions.BasicUser
    @Operation(description = "Lists job attempts.")
    @GetMapping
    public IResponse<List<JobAttemptLiteVO>> listAttempts(
            @EcmaSafeId @PathVariable Long jobId
    ) {
        authing.jobs().ensure(JobAccess.VIEW, jobId);
        return ok(assembler.liteVO(
            attemptRepo.listByJobId(jobId)
        ));
    }

    @Permissions.BasicUser
    @Operation(description = "Cancels job attempt.")
    @PostMapping("/{attempt}/cancel")
    public IResponse<Void> cancel(
            @EcmaSafeId @PathVariable Long jobId,
            @PathVariable Integer attempt
    ) {
        authing.jobs().ensure(JobAccess.CONTROL, jobId);
        return manualService.cancel(jobId, attempt);
    }

    @Permissions.BasicUser
    @Operation(description = "Retries job attempt.")
    @PostMapping("/{attempt}/retry")
    public IResponse<JobAttemptStub> retry(
            @EcmaSafeId @PathVariable Long jobId,
            @PathVariable Integer attempt
    ) {
        authing.jobs().ensure(JobAccess.CONTROL, jobId);
        return manualService.retry(jobId, attempt);
    }

    @Permissions.BasicUser
    @Operation(description = "Confirms job attempt.")
    @PostMapping("/{attempt}/manual/confirm")
    public IResponse<Void> manualConfirm(
            @EcmaSafeId @PathVariable Long jobId,
            @PathVariable Integer attempt
    ) {
        authing.jobs().ensure(JobAccess.CONTROL, jobId);
        return manualService.confirm(jobId, attempt);
    }

    @Permissions.BasicUser
    @Operation(description = "Rejects the manual confirmation for a job attempt, canceling its execution.")
    @PostMapping("/{attempt}/manual/reject")
    public IResponse<Void> manualReject(
            @EcmaSafeId @PathVariable Long jobId,
            @PathVariable Integer attempt
    ) {
        authing.jobs().ensure(JobAccess.CONTROL, jobId);
        return manualService.reject(jobId, attempt);
    }
}
