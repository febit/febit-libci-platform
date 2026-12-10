/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.service;

import org.febit.boot.util.Errors;
import org.springframework.stereotype.Service;

import org.febit.libci.platform.console.config.JobArtifactProps;
import org.febit.libci.platform.console.repository.JobArtifactRepo;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

@Service
@lombok.RequiredArgsConstructor
public class JobArtifactDownloadService {

    private final JobArtifactRepo artifactRepo;
    private final JobArtifactProps props;

    public Download require(long jobId, int attempt, UUID artifactId) throws IOException {
        var po = artifactRepo.require(artifactId);
        // Mismatch must read as not found, never as a distinct error, to avoid leaking artifact existence.
        Errors.NOT_FOUND.whenFalse(
                po.getJobId() == jobId && po.getJobAttempt() == attempt,
                "Artifact not found: {0}", artifactId
        );

        var baseDir = Path.of(props.storeDir()).normalize();
        var path = baseDir.resolve(po.getStorePath()).normalize();
        // The stored path comes from the coordinator's relativize(), so an escaping one can only be a tampered row.
        Errors.NOT_FOUND.whenFalse(path.startsWith(baseDir), "Artifact file not found: {0}", artifactId);
        Errors.NOT_FOUND.whenFalse(Files.exists(path), "Artifact file not found: {0}", artifactId);
        return new Download(path, po.getFileName(), Files.size(path));
    }

    public record Download(Path path, String fileName, long size) {
    }
}
