/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.api;

import org.febit.lang.protocol.BusinessException;
import org.febit.lang.protocol.IBasicApi;
import org.febit.lang.protocol.IResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import org.febit.libci.platform.common.auth.Permissions;
import org.febit.libci.platform.common.domain.stub.JobAttemptStub;
import org.febit.libci.platform.common.domain.stub.JobStub;
import org.febit.libci.platform.common.domain.stub.RunnerStub;
import org.febit.libci.platform.common.web.JsonApiMapping;
import org.febit.libci.platform.workflow.contract.model.ClaimedJob;
import org.febit.libci.platform.workflow.contract.model.JobClaimVO;
import org.febit.libci.platform.workflow.contract.model.JobReport;
import org.febit.libci.platform.workflow.contract.model.JobStateVO;
import org.febit.libci.platform.workflow.contract.model.LifecycleErrors;
import org.febit.libci.platform.workflow.contract.model.ScheduledJobPage;
import org.febit.libci.platform.workflow.contract.state.JobState;
import org.febit.libci.platform.workflow.contract.state.PipelineState;
import org.febit.libci.platform.workflow.contract.state.StageState;
import org.febit.libci.platform.workflow.lifecycle.Lifecycle;
import org.febit.libci.platform.workflow.service.JobAttemptCache;
import org.febit.libci.platform.workflow.store.JobStore;
import org.febit.libci.platform.workflow.store.ScheduledJobScanner;
import org.febit.libci.platform.workflow.support.LifecycleMetrics;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Size;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

import java.util.List;

@Slf4j
@RestController
@Tag(name = "Workflow Jobs")
@JsonApiMapping("/api/v1/workflow/jobs")
@lombok.RequiredArgsConstructor
public class JobApi implements IBasicApi {

    private final Lifecycle<PipelineState, StageState, JobState> lifecycle;

    private final JobStore jobStore;
    private final ScheduledJobScanner scheduledJobScanner;
    private final JobAttemptCache attemptCache;
    private final LifecycleMetrics metrics;

    @Permissions.Internal
    @Operation(description = "Returns job state.")
    @GetMapping("/{jobId}/attempts/{attempt}/state")
    @ApiResponse(responseCode = "404", description = "Job not found")
    public IResponse<JobStateVO> state(
            @PathVariable Long jobId,
            @PathVariable Integer attempt
    ) {
        var stub = attemptCache.stub(jobId, attempt);
        var state = jobStore.find(stub);
        if (state == null) {
            throw LifecycleErrors.LIFECYCLE_JOB_NOT_FOUND.exception("Job state not found: {0}", stub);
        }
        return ok(JobStateVO.of(state.key(), state.value(), state.version()));
    }

    @Permissions.Internal
    @Operation(description = "Returns job scheduled.")
    @GetMapping("/scheduled")
    public IResponse<ScheduledJobPage> scheduled(
            @Nullable @Size(max = 255) @RequestParam(required = false) String after,
            @RequestParam int size
    ) {
        try {
            return ok(scheduledJobScanner.page(after, size));
        } catch (Exception e) {
            log.error("[Workflow] Failed to scan scheduled jobs after={} size={}", after, size, e);
            return LifecycleErrors.LIFECYCLE_JOB_SCAN_FAILED.response("Failed to scan scheduled jobs");
        }
    }

    @Permissions.Internal
    @Operation(description = "Claims job.")
    @PostMapping("/{jobId}/attempts/{attempt}/claim")
    public IResponse<JobClaimVO> claim(
            @PathVariable Long jobId,
            @PathVariable Integer attempt,
            @RequestParam Long runnerId
    ) {
        var stub = attemptCache.stub(jobId, attempt);
        var runner = RunnerStub.of(runnerId);
        log.debug("[Workflow] Job claim received jobId={} attempt={} runnerId={}", jobId, attempt, runnerId);
        var claimed = lifecycle.job().claim(stub, runner);
        if (claimed instanceof ClaimedJob<?>) {
            log.info("[Workflow] Job claimed jobId={} attempt={} runnerId={}", jobId, attempt, runnerId);
        } else {
            log.debug("[Workflow] Job claim rejected: jobId={} attempt={} runnerId={} reason={}",
                    jobId, attempt, runnerId, claimed);
        }
        return ok(JobClaimVO.of(claimed));
    }

    @Permissions.Internal
    @Operation(description = "Reports job.")
    @PostMapping("/report")
    public IResponse<Void> report(
            @RequestBody JobReport report
    ) {
        log.debug("[Workflow] Job report received attempt={} status={}", report.stub(), report.status());
        var completed = lifecycle.job().complete(report);
        if (!completed.isOk()) {
            log.warn("[Workflow] Failed to apply job report: attempt={} status={} message={}",
                    report.stub(), report.status(), completed.message());
        }
        return completed.toResponse();
    }

    @Permissions.Internal
    @Operation(description = "Cancels job.")
    @PostMapping("/{jobId}/attempts/{attempt}/cancel")
    public IResponse<Void> cancel(
            @PathVariable Long jobId,
            @PathVariable Integer attempt,
            @RequestParam String reason
    ) {
        var stub = attemptCache.stub(jobId, attempt);
        log.debug("[Workflow] Job cancel received jobId={} attempt={} reason={}", jobId, attempt, reason);
        try {
            var result = lifecycle.job().cancel(stub, reason);
            if (!result.isOk()) {
                return result.toResponse();
            }
            metrics.jobs().canceledManual(1);
            return IResponse.ok();
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("[Workflow] Failed to cancel job: jobId={} attempt={}", jobId, attempt, e);
            throw LifecycleErrors.LIFECYCLE_JOB_CANCEL_INTERNAL_ERROR.exception("Internal error while canceling job: {0}", stub);
        }
    }

    @Permissions.Internal
    @Operation(description = "Retries job.")
    @PostMapping("/{jobId}/attempts/{attempt}/retry")
    public IResponse<JobAttemptStub> retry(
            @PathVariable Long jobId,
            @PathVariable Integer attempt
    ) {
        var job = attemptCache.stub(jobId, attempt).job();
        log.debug("[Workflow] Retry received pipeline={} job={}", job.pipeline(), job);
        var result = lifecycle.pipeline().retry(job.pipeline(), List.of(job));
        if (!result.isOk()) {
            log.warn(
                    "[Workflow] Retry failed: pipeline={} job={} code={}",
                    job.pipeline(), job, result.error().name()
            );
            return result.<JobAttemptStub>propagate().toResponse();
        }
        var jobs = result.value();
        metrics.pipelines().retried();
        if (jobs != null && !jobs.isEmpty()) {
            metrics.jobs().manualRetried(jobs.size());
            return IResponse.ok(jobs.getFirst());
        }
        return IResponse.ok();
    }

    @Permissions.Internal
    @Operation(description = "Returns job heartbeat.")
    @PostMapping("/{pipelineId}/stages/{stageIid}/jobs/{jobIid}/heartbeat")
    public IResponse<Void> heartbeat(
            @PathVariable Long pipelineId,
            @PathVariable Integer stageIid,
            @PathVariable Integer jobIid
    ) {
        jobStore.heartbeat().touch(JobStub.of(pipelineId, stageIid, jobIid));
        return IResponse.ok();
    }

    @Permissions.Internal
    @Operation(description = "Confirms job.")
    @PostMapping("/{jobId}/attempts/{attempt}/manual/confirm")
    public IResponse<Void> manualConfirm(
            @PathVariable Long jobId,
            @PathVariable Integer attempt
    ) {
        var stub = attemptCache.stub(jobId, attempt);
        var result = lifecycle.job().confirmManual(stub);
        if (!result.isOk()) {
            log.warn(
                    "[Workflow] Manual job confirm failed jobId={} attempt={} result={}",
                    jobId, attempt, result
            );
            return result.toResponse();
        }
        return IResponse.ok();
    }

    @Permissions.Internal
    @Operation(description = "Cancels job.")
    @PostMapping("/{jobId}/attempts/{attempt}/manual/cancel")
    public IResponse<Void> manualCancel(
            @PathVariable Long jobId,
            @PathVariable Integer attempt
    ) {
        var stub = attemptCache.stub(jobId, attempt);
        var result = lifecycle.job().cancel(stub, "canceled by manual api");
        if (!result.isOk()) {
            log.warn(
                    "[Workflow] Manual job cancel failed jobId={} attempt={} result={}",
                    jobId, attempt, result
            );
            return result.toResponse();
        }
        metrics.jobs().canceledManual(1);
        return IResponse.ok();
    }
}
