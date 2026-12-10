/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.api;

import org.springframework.stereotype.Controller;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseBody;

import org.febit.libci.platform.common.auth.Permissions;
import org.febit.libci.platform.common.domain.access.JobAccess;
import org.febit.libci.platform.common.validation.EcmaSafeId;
import org.febit.libci.platform.console.auth.ProjectAuthing;
import org.febit.libci.platform.console.service.JobArtifactDownloadService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.UUID;

@Slf4j
@Tag(name = "Job Artifacts")
@Validated
@lombok.RequiredArgsConstructor
@Controller
@ResponseBody
@RequestMapping("/api/v1/jobs/{jobId}/attempts")
public class JobArtifactDownloadApi {

    private final ProjectAuthing authing;
    private final JobArtifactDownloadService service;

    @Permissions.BasicUser
    @Operation(description = "Downloads job artifact.")
    @GetMapping("/{attempt}/artifacts/{artifactId}/download")
    @ApiResponse(responseCode = "200", description = "Artifact streamed as application/octet-stream")
    @ApiResponse(responseCode = "404", description = "Job, attempt, or artifact not found")
    public void download(
            @EcmaSafeId @PathVariable("jobId") Long jobId,
            @PathVariable("attempt") int attempt,
            @PathVariable("artifactId") UUID artifactId,
            HttpServletResponse response
    ) throws IOException {
        authing.jobs().ensure(JobAccess.VIEW, jobId);

        var artifact = service.require(jobId, attempt, artifactId);
        if (JobArtifactDownloadSupport.write(response, artifact, jobId, artifactId)) {
            log.info(
                    "[Api] Artifact downloaded accountId={} jobId={} attempt={} artifactId={} fileName={} size={}",
                    authing.accountId(), jobId, attempt, artifactId, artifact.fileName(), artifact.size()
            );
        }
    }
}
