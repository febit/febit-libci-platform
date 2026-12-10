/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.api;

import org.febit.boot.util.Errors;
import org.febit.lang.protocol.IResponse;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Controller;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.multipart.MultipartFile;

import org.febit.libci.platform.common.auth.Permissions;
import org.febit.libci.platform.runner.coordinator.model.artifact.ArtifactMetadata;
import org.febit.libci.platform.runner.coordinator.service.ArtifactService;
import org.febit.libci.platform.runner.coordinator.service.JobAuthing;
import org.febit.libci.platform.runner.coordinator.util.IGitlabV4Api;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Size;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

@Slf4j
@Tag(name = "Job Artifacts")
@Validated
@Controller
@ResponseBody
@RequestMapping({
        IGitlabV4Api.API_PREFIX + "jobs/{jobId}/artifacts"
})
@lombok.RequiredArgsConstructor
public class JobArtifactApi implements IGitlabV4Api {

    private final ArtifactService service;
    private final JobAuthing jobAuthing;
    private final HttpServletResponse response;

    @Operation(description = "Downloads job artifact.")
    @GetMapping
    @Permissions.RunnerJob
    @ApiResponse(responseCode = "200", description = "Artifact streamed as application/octet-stream")
    @ApiResponse(responseCode = "404", description = "Job, attempt, or artifact not found, or caller has no access")
    public void download(
            @PathVariable Long jobId,
            @RequestParam(value = "direct_download", required = false)
            @Nullable Boolean directDownload
    ) throws IOException {
        var attempt = jobAuthing.verify(jobId);
        // TODO: return 302 to a presigned storage URL once object storage lands (#7).
        var artifact = service.require(attempt);
        var encodedName = URLEncoder.encode(artifact.fileName(), StandardCharsets.UTF_8)
                .replace("+", "%20");
        log.debug("[Artifact] Downloading jobId={} path={} fileName={}", jobId, artifact.path(), encodedName);

        response.addHeader("Content-Type", "application/zip");
        response.addHeader("Content-Disposition", "attachment; filename=\"" + encodedName + "\"");
        response.addHeader("Content-Length", String.valueOf(artifact.size()));

        try (var out = response.getOutputStream()) {
            Files.copy(artifact.path(), out);
        } catch (IOException e) {
            // Once the response is committed the failure is the client hanging up, not a storage error.
            if (response.isCommitted()) {
                log.warn("[Artifact] Download interrupted jobId={} path={}", jobId, artifact.path(), e);
                return;
            }
            throw e;
        }
    }

    @Operation(description = "Uploads job artifact.")
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ApiResponse(responseCode = "201", description = "Artifact stored")
    @ApiResponse(responseCode = "413", description = "Upload exceeds the multipart limit")
    @Permissions.RunnerJob
    public IResponse<Void> upload(
            @PathVariable Long jobId,
            @Nullable
            @Size(max = 32)
            @RequestParam(value = "expire_in", required = false)
            String expireIn,
            @Nullable
            @Size(max = 32)
            @RequestParam(value = "artifact_format", required = false)
            String artifactFormat,
            @Nullable
            @Size(max = 32)
            @RequestParam(value = "artifact_type", required = false)
            String artifactType,
            @RequestPart("file") MultipartFile file
    ) {
        var filename = file.getOriginalFilename();
        Errors.BAD_REQUEST.whenNull(filename, "Artifact filename is required");
        assert filename != null;
        Errors.BAD_REQUEST.whenFalse(
                filename.length() <= 255, "Artifact filename exceeds 255 characters");

        var attempt = jobAuthing.verify(jobId);

        var metadata = ArtifactMetadata.builder()
                .attempt(attempt)
                .filename(filename)
                .size(file.getSize())
                .expireIn(expireIn)
                .format(artifactFormat)
                .type(artifactType)
                .build();

        try {
            service.store(metadata, file);
        } catch (IOException e) {
            log.error("[Artifact] Failed to store artifact: jobId={}", jobId, e);
            throw Errors.SYSTEM.exception("Failed to store artifact");
        }
        return created();
    }

}
