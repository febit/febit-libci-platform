/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.api;

import org.springframework.http.MediaType;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import org.febit.libci.platform.common.auth.Permissions;
import org.febit.libci.platform.common.domain.access.JobAccess;
import org.febit.libci.platform.common.validation.EcmaSafeId;
import org.febit.libci.platform.console.auth.ProjectAuthing;
import org.febit.libci.platform.console.realtime.trace.JobTraceService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

@Tag(name = "Job Traces")
@RestController
@Validated
@lombok.RequiredArgsConstructor
@RequestMapping("/api/v1/jobs/{jobId}/attempts/{attempt}/trace")
public class JobTraceSseApi {

    private final ProjectAuthing authing;
    private final JobTraceService service;

    @Permissions.BasicUser
    @Operation(description = "Streams job trace over SSE.")
    @GetMapping(
            value = "/sse",
            produces = MediaType.TEXT_EVENT_STREAM_VALUE
    )
    @ApiResponse(responseCode = "200", description = "Server-Sent Events stream of the execution trace")
    @ApiResponse(responseCode = "404", description = "Job or attempt not found")
    public SseEmitter sse(
            @EcmaSafeId @PathVariable Long jobId,
            @PathVariable Integer attempt,
            @RequestParam(defaultValue = "1") long after,
            @RequestParam(defaultValue = JobTraceService.DEFAULT_LIMIT) int limit
    ) {
        authing.jobs().ensure(JobAccess.VIEW, jobId);
        var emitter = new SseEmitter(JobTraceService.SSE_TIMEOUT_MS);
        service.follow(jobId, attempt, after, JobTraceService.clampLimit(limit), emitter);
        return emitter;
    }
}
