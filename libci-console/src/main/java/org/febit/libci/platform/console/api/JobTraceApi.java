/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.api;

import org.febit.boot.util.Errors;
import org.febit.lang.protocol.IBasicApi;
import org.febit.lang.protocol.IResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

import org.febit.libci.platform.common.auth.Permissions;
import org.febit.libci.platform.common.domain.access.JobAccess;
import org.febit.libci.platform.common.validation.EcmaSafeId;
import org.febit.libci.platform.common.web.JsonApiMapping;
import org.febit.libci.platform.console.auth.ProjectAuthing;
import org.febit.libci.platform.console.realtime.trace.JobTraceService;
import org.febit.libci.platform.console.realtime.trace.TracePage;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

@Slf4j
@Tag(name = "Job Traces")
@JsonApiMapping("/api/v1/jobs/{jobId}/attempts/{attempt}")
@lombok.RequiredArgsConstructor
public class JobTraceApi implements IBasicApi {

    private final JobTraceService traceService;
    private final ProjectAuthing authing;

    @Permissions.BasicUser
    @Operation(description = "Pages job trace.")
    @GetMapping("/trace")
    public IResponse<TracePage> page(
            @EcmaSafeId @PathVariable Long jobId,
            @PathVariable Integer attempt,
            @Nullable @RequestParam(required = false) Long before,
            @Nullable @RequestParam(required = false) Long after,
            @RequestParam(defaultValue = JobTraceService.DEFAULT_LIMIT) int limit
    ) {
        authing.jobs().ensure(JobAccess.VIEW, jobId);
        if (before != null && after != null) {
            return Errors.ILLEGAL_ARG.response(JobTraceService.BEFORE_AFTER_EXCLUSIVE);
        }
        int capped = JobTraceService.clampLimit(limit);
        log.debug(
                "[Api] Trace page accountId={} jobId={} attempt={} before={} after={} limit={}",
                authing.accountId(), jobId, attempt, before, after, capped
        );
        return ok(traceService.page(jobId, attempt, before, after, capped));
    }
}
