/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.service;

import org.febit.boot.util.Errors;
import org.febit.lang.jackson.JacksonUtils;
import org.febit.lang.util.Lists;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import org.febit.libci.engine.model.spec.ArtifactsSpec;
import org.febit.libci.platform.common.domain.stub.JobAttemptStub;
import org.febit.libci.platform.common.util.DotenvExtractor;
import org.febit.libci.platform.runner.coordinator.config.JobArtifactProps;
import org.febit.libci.platform.runner.coordinator.model.artifact.ArtifactMetadata;
import org.febit.libci.platform.runner.coordinator.repository.JobArtifactRepo;
import org.febit.libci.platform.runner.coordinator.repository.JobPlanRepo;
import org.febit.libci.platform.runner.coordinator.util.RunnerErrors;

import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;

@Slf4j
@Service
@lombok.RequiredArgsConstructor
public class ArtifactService {

    private static final String METADATA_FILE = ".metadata.json";

    private final JobArtifactProps props;
    private final JobArtifactRepo artifactRepo;
    private final JobPlanRepo jobPlanRepo;

    public record Download(Path path, String fileName, long size) {
    }

    private Path artifactFile(Path baseDir, JobAttemptStub stub) {
        return baseDir.resolve(
                String.valueOf(stub.pipelineId()),
                String.valueOf(stub.jobIid()),
                String.valueOf(stub.attempt()),
                "artifact.raw"
        );
    }

    public void store(ArtifactMetadata metadata, MultipartFile file) throws IOException {
        var maxBytes = props.maxBytes().toBytes();
        RunnerErrors.RUNNER_UPLOAD_TOO_LARGE.whenFalse(
                file.getSize() <= maxBytes,
                "Artifact exceeds the size limit {0}: {1} bytes",
                maxBytes, file.getSize()
        );

        var attempt = metadata.attempt();
        var baseDir = Path.of(props.storeDir());
        var artifactPath = artifactFile(baseDir, attempt);
        var dir = artifactPath.getParent();
        Files.createDirectories(dir);

        try (var in = file.getInputStream()) {
            Files.copy(in, artifactPath, StandardCopyOption.REPLACE_EXISTING);
        }
        Files.writeString(dir.resolve(METADATA_FILE), JacksonUtils.jsonify(metadata));

        var dotenvReportPaths = dotenvReportPaths(attempt);
        var dotEnvReports = DotenvExtractor.extract(dotenvReportPaths, artifactPath);
        artifactRepo.create(attempt, metadata, baseDir.relativize(artifactPath).toString(), dotEnvReports);
        log.info(
                "[Artifact] Artifact stored metadata={} dotenvReports={}/{}",
                metadata, dotEnvReports.size(), dotenvReportPaths.size()
        );
    }

    private List<String> dotenvReportPaths(JobAttemptStub attempt) {
        var spec = jobPlanRepo.requireSpecBy(attempt.job());
        var artifacts = spec.artifacts();
        if (artifacts == null) {
            return List.of();
        }
        var raw = artifacts.reports().get(ArtifactsSpec.ReportKind.DOTENV);
        if (!(raw instanceof List<?> list)) {
            return List.of();
        }
        if (list.isEmpty()) {
            return List.of();
        }
        return Lists.collect(
                list,
                String::valueOf
        );
    }

    public Download require(JobAttemptStub attempt) throws IOException {
        var art = artifactRepo.require(attempt);
        var jobId = art.getJobId();

        var baseDir = Path.of(props.storeDir()).normalize();
        var path = baseDir.resolve(art.getStorePath()).normalize();
        // The stored path comes from our own relativize(), so an escaping one can only be a tampered or stale row.
        Errors.NOT_FOUND.whenFalse(path.startsWith(baseDir), "Artifacts not found for job: {0}", jobId);
        Errors.NOT_FOUND.whenFalse(Files.exists(path), "Artifacts not found for job: {0}", jobId);
        return new Download(path, art.getFileName(), Files.size(path));
    }
}
