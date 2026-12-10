/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.api;

import org.febit.boot.util.Errors;
import org.febit.lang.protocol.IBasicApi;
import org.febit.lang.protocol.IResponse;
import org.springframework.stereotype.Controller;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import org.febit.libci.platform.common.auth.Permissions;
import org.febit.libci.platform.common.domain.stub.JobAttemptStub;
import org.febit.libci.platform.runner.coordinator.component.GitlabJobHeaders;
import org.febit.libci.platform.runner.coordinator.config.JobTraceProps;
import org.febit.libci.platform.runner.coordinator.repository.JobAttemptRepo;
import org.febit.libci.platform.runner.coordinator.service.JobAuthing;
import org.febit.libci.platform.runner.coordinator.service.TracePatchResult;
import org.febit.libci.platform.runner.coordinator.service.TraceService;
import org.febit.libci.platform.runner.coordinator.util.ContentRange;
import org.febit.libci.platform.runner.coordinator.util.IGitlabV4Api;
import org.febit.libci.platform.runner.coordinator.util.RunnerErrors;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Size;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;

@Slf4j
@Tag(name = "Jobs Trace")
@Validated
@Controller
@ResponseBody
@RequestMapping({
        IGitlabV4Api.API_PREFIX + "jobs"
})
@lombok.RequiredArgsConstructor
public class JobTraceApi implements IBasicApi {

    private static final int MAX_TRACE_CHUNK_BYTES = 8 * 1024 * 1024;
    private static final String RANGE_HEADER = "Range";

    private final TraceService service;
    private final JobAuthing jobAuthing;
    private final JobTraceProps props;
    private final JobAttemptRepo attemptRepo;
    private final HttpServletResponse response;

    @Operation(description = "Patches job trace.")
    @PatchMapping(
            value = "/{id}/trace",
            consumes = "text/plain"
    )
    @ApiResponse(responseCode = "202", description = "Trace appended")
    @ApiResponse(responseCode = "413", description = "Trace chunk exceeds the accepted size")
    @ApiResponse(
            responseCode = "416",
            description = "Offset does not match the stored trace size; resend from the returned Range"
    )
    @Permissions.RunnerJob
    public IResponse<Void> patch(
            @PathVariable("id")
            Long id,

            @Nullable
            @RequestParam(value = "debug_trace", required = false)
            Boolean debugTrace,

            @Size(max = 255)
            @RequestHeader(value = "Content-Range")
            String contentRange,

            @RequestBody byte[] chunk
    ) {
        var attempt = jobAuthing.verifyWritable(id);

        RunnerErrors.RUNNER_TRACE_TOO_LARGE.whenFalse(
                chunk.length <= MAX_TRACE_CHUNK_BYTES,
                "Trace chunk too large: {0} bytes, max {1}", chunk.length, MAX_TRACE_CHUNK_BYTES
        );

        var range = ContentRange.of(contentRange);
        Errors.ILLEGAL_ARG.whenFalse(range.isValid(), "Invalid Content-Range: {0}", contentRange);

        if (Boolean.TRUE.equals(debugTrace)) {
            log.info("[Trace] Trace patching {} bytes jobId={} range={}", chunk.length, id, contentRange);
        }

        TracePatchResult result;
        try {
            result = service.patch(attempt, range, chunk);
        } catch (IOException e) {
            log.error("[Trace] Failed to append trace: jobId={}", id, e);
            throw Errors.SYSTEM.exception("Failed to append trace, jobId={0}", id);
        }

        switch (result) {
            case TracePatchResult.Appended(var nextOffset) -> {
                response.addHeader(RANGE_HEADER, "0-" + nextOffset);
                applyJobHeaders(id, attempt);
            }
            case TracePatchResult.RangeMismatch(var storedSize, var requestedStart) -> {
                response.addHeader(RANGE_HEADER, "0-" + storedSize);
                applyJobHeaders(id, attempt);
                throw RunnerErrors.RUNNER_TRACE_RANGE_MISMATCH.exception(
                        "Trace offset mismatch: stored {0} bytes but the chunk starts at {1}",
                        storedSize, requestedStart
                );
            }
        }

        // NOTE: GitLab Runner ONLY accept 202.
        return accepted();
    }

    // A long job that only uploads trace learns about cancellation through these headers, including the 416 path.
    private void applyJobHeaders(long jobId, JobAttemptStub attempt) {
        GitlabJobHeaders.apply(
                response,
                props.updateIntervalSeconds(),
                attemptRepo.requireStatus(jobId, attempt.attempt())
        );
    }

}
