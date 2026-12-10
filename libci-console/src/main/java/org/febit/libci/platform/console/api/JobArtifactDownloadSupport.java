/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.api;

import org.febit.libci.platform.console.service.JobArtifactDownloadService.Download;

import lombok.extern.slf4j.Slf4j;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.UUID;

@Slf4j
public final class JobArtifactDownloadSupport {

    private JobArtifactDownloadSupport() {
    }

    /**
     * @return false when the client hung up mid-stream and the committed response cannot be written again
     */
    public static boolean write(
            HttpServletResponse response,
            Download artifact,
            long jobId,
            UUID artifactId
    ) throws IOException {
        // Content-Disposition takes a space as %20, never the '+x-www-form-urlencoded' '+'.
        var encodedName = URLEncoder.encode(artifact.fileName(), StandardCharsets.UTF_8)
                .replace("+", "%20");
        response.setHeader("Content-Type", "application/octet-stream");
        response.setHeader("Content-Disposition",
                "attachment; filename=\"" + encodedName + "\"; filename*=UTF-8''" + encodedName);
        response.setHeader("Content-Length", String.valueOf(artifact.size()));
        try (var out = response.getOutputStream()) {
            Files.copy(artifact.path(), out);
        } catch (IOException e) {
            // A committed response cannot switch to an error status; the client sees a truncated download.
            // isCommitted() cannot separate a client hang-up from a storage fault, so keep the evidence at WARN.
            if (response.isCommitted()) {
                log.warn("[Api] Artifact download interrupted jobId={} artifactId={}", jobId, artifactId, e);
                return false;
            }
            throw e;
        }
        return true;
    }
}
