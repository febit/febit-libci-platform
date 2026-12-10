/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.api;

import org.febit.boot.util.Errors;
import org.febit.lang.protocol.IResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;

import org.febit.libci.platform.common.auth.Permissions;
import org.febit.libci.platform.common.web.JsonApiMapping;
import org.febit.libci.platform.runner.coordinator.component.GitlabJobHeaders;
import org.febit.libci.platform.runner.coordinator.config.JobTraceProps;
import org.febit.libci.platform.runner.coordinator.model.job.JobUpdateForm;
import org.febit.libci.platform.runner.coordinator.repository.JobAttemptRepo;
import org.febit.libci.platform.runner.coordinator.service.JobAuthing;
import org.febit.libci.platform.runner.coordinator.service.JobReportService;
import org.febit.libci.platform.runner.coordinator.service.JobReportService.ReportOutcome;
import org.febit.libci.platform.runner.coordinator.util.IGitlabV4Api;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import jakarta.servlet.http.HttpServletResponse;

import static org.febit.lang.util.Defaults.nvl;

@Tag(name = "Jobs")
@JsonApiMapping({
        IGitlabV4Api.API_PREFIX + "jobs"
})
@lombok.RequiredArgsConstructor
public class JobApi implements IGitlabV4Api {

    private final JobReportService jobReportService;
    private final JobAuthing jobAuthing;
    private final JobTraceProps props;
    private final JobAttemptRepo attemptRepo;
    private final HttpServletResponse response;

    @Operation(description = "Updates job.")
    @PutMapping(value = "/{id}")
    @ApiResponse(
            responseCode = "412",
            description = "Reported trace size or checksum disagrees with the stored trace; resend the log from offset 0"
    )
    @ApiResponse(responseCode = "202", description = "Terminal report conflicted; runner should retry")
    @Permissions.RunnerJob
    public IResponse<Void> update(
            @PathVariable Long id,
            @RequestBody @Valid JobUpdateForm form
    ) {
        var attempt = jobAuthing.verifyWritable(id);
        var outcome = jobReportService.update(jobAuthing.runner(), attempt, form);
        GitlabJobHeaders.apply(
                response,
                props.updateIntervalSeconds(),
                attemptRepo.requireStatus(id, attempt.attempt())
        );
        return switch (outcome) {
            case ReportOutcome.Applied() -> ok();
            case ReportOutcome.Retryable retry -> IResponse.ok(202, "JOB_REPORT_PENDING",
                    withCause("Job report not yet applied", retry.code(), retry.message()), null);
            case ReportOutcome.Failed failure -> throw Errors.SYSTEM.exception(
                    withCause("Failed to apply job report", failure.code(), failure.message()));
        };
    }

    private static String withCause(String prefix, String code, String message) {
        if (code == null && message == null) {
            return prefix;
        }
        return prefix + ": " + nvl(code, "unknown") + " " + nvl(message, "no message");
    }

}
