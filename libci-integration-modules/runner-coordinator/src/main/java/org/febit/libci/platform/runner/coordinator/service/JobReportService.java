/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.service;

import org.febit.boot.util.Errors;
import org.springframework.stereotype.Service;

import org.febit.libci.platform.common.domain.job.JobAttemptStatus;
import org.febit.libci.platform.common.domain.stub.JobAttemptStub;
import org.febit.libci.platform.common.domain.stub.RunnerStub;
import org.febit.libci.platform.runner.coordinator.component.WorkflowHeartbeat;
import org.febit.libci.platform.runner.coordinator.model.job.JobUpdateForm;
import org.febit.libci.platform.runner.coordinator.util.RunnerErrors;
import org.febit.libci.platform.workflow.client.WfJobApi;
import org.febit.libci.platform.workflow.contract.model.JobReport;

import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.time.Instant;

import static org.febit.lang.util.Defaults.nvl;

@Slf4j
@Service
@lombok.RequiredArgsConstructor
public class JobReportService {

    public sealed interface ReportOutcome
            permits ReportOutcome.Applied, ReportOutcome.Retryable, ReportOutcome.Failed {

        static Applied applied() {
            return new Applied();
        }

        static Retryable retryable(String code, String message) {
            return new Retryable(code, message);
        }

        static Failed failed(String code, String message) {
            return new Failed(code, message);
        }

        record Applied() implements ReportOutcome {
        }

        record Retryable(String code, String message) implements ReportOutcome {
        }

        record Failed(String code, String message) implements ReportOutcome {
        }
    }

    private static final int CONFLICT = 409;

    private final WorkflowHeartbeat heartbeat;
    private final TraceService traceService;
    private final WfJobApi jobApi;

    /**
     * Answering 412 makes the runner resend the whole trace from offset 0 before reporting the final state. The stored
     * log must be discarded first, otherwise the resend would replay its identical prefix and never repair the tail.
     */
    private void assertStoredTrace(JobAttemptStub attempt, JobUpdateForm.TraceOutput output) {
        var reportedSize = output.bytesize();
        var reportedChecksum = output.checksum();
        if (reportedSize == null && reportedChecksum == null) {
            return;
        }
        TraceService.StoredTrace stored;
        try {
            stored = traceService.stateOf(attempt);
        } catch (IOException e) {
            log.error("[JobReq] Failed to read stored trace state attempt={}", attempt, e);
            throw Errors.SYSTEM.exception("Failed to read job trace state");
        }

        String mismatch = null;
        if (reportedSize != null && reportedSize != stored.size()) {
            mismatch = "Trace size mismatch: runner reported " + reportedSize + " bytes, stored " + stored.size();
        } else if (reportedChecksum != null && !reportedChecksum.equalsIgnoreCase(stored.checksum())) {
            mismatch = "Trace checksum mismatch: runner reported " + reportedChecksum + ", stored " + stored.checksum();
        }
        if (mismatch == null) {
            return;
        }

        log.warn("[JobReq] Rejecting stored trace attempt={} reason={}", attempt, mismatch);
        try {
            traceService.reset(attempt);
        } catch (IOException e) {
            log.error("[JobReq] Failed to reset rejected trace attempt={}", attempt, e);
            throw Errors.SYSTEM.exception("Failed to reset job trace");
        }
        throw RunnerErrors.RUNNER_TRACE_CHECKSUM_MISMATCH.exception(mismatch);
    }

    public ReportOutcome update(RunnerStub runner, JobAttemptStub attempt, JobUpdateForm form) {

        log.debug("[JobReq] Job update runner={} attempt={} state={}", runner, attempt, form.state());
        heartbeat.runner(runner.id());
        heartbeat.job(attempt);

        if (form.state() == null) {
            return ReportOutcome.applied();
        }

        var status = form.state().getStatus();
        if (status == JobAttemptStatus.RUNNING) {
            return ReportOutcome.applied();
        }
        if (status == JobAttemptStatus.CANCELING) {
            log.debug("[JobReq] Job canceling attempt={}", attempt);
            return ReportOutcome.applied();
        }
        if (!status.isTerminal()) {
            log.debug("[JobReq] Skip non-terminal report (not forwarded): status={} attempt={}", status, attempt);
            return ReportOutcome.applied();
        }
        var traceOutput = nvl(form.output(), JobUpdateForm.EMPTY_TRACE_OUTPUT);
        assertStoredTrace(attempt, traceOutput);

        var report = JobReport.builder()
                .stub(attempt)
                .runner(runner)
                .status(status)
                .exitCode(form.exitCode())
                .failureReason(form.failureReason())
                .traceChecksum(traceOutput.checksum())
                .traceSizeBytes(traceOutput.bytesize())
                .completedAt(Instant.now())
                .build();
        var reported = jobApi.report(report);
        if (reported.isFailed()) {
            if (reported.status() == CONFLICT) {
                log.warn(
                        "[JobReq] Job report conflict, retry requested: attempt={} code={} message={}",
                        attempt, reported.getCode(), reported.getMessage()
                );
                return ReportOutcome.retryable(reported.getCode(), reported.getMessage());
            }
            log.error(
                    "[JobReq] Failed to forward job report: attempt={} code={} message={}",
                    attempt, reported.getCode(), reported.getMessage()
            );
            return ReportOutcome.failed(reported.getCode(), reported.getMessage());
        }
        return ReportOutcome.applied();
    }
}
