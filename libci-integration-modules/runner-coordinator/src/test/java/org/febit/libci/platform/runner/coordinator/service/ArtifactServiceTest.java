/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.service;

import org.febit.lang.protocol.BusinessException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.util.unit.DataSize;
import org.springframework.web.multipart.MultipartFile;

import org.febit.libci.engine.model.spec.ArtifactsSpec;
import org.febit.libci.engine.model.spec.DefaultSpec;
import org.febit.libci.engine.model.spec.JobSpec;
import org.febit.libci.platform.common.domain.artifact.DotenvReport;
import org.febit.libci.platform.common.domain.stub.JobAttemptStub;
import org.febit.libci.platform.common.domain.stub.JobStub;
import org.febit.libci.platform.jmodel.po.JobArtifactPO;
import org.febit.libci.platform.runner.coordinator.config.JobArtifactProps;
import org.febit.libci.platform.runner.coordinator.model.artifact.ArtifactMetadata;
import org.febit.libci.platform.runner.coordinator.repository.JobArtifactRepo;
import org.febit.libci.platform.runner.coordinator.repository.JobPlanRepo;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.Serializable;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ArtifactServiceTest {

    private static final JobAttemptStub STUB = JobAttemptStub.of(JobStub.of(10L, 1, 7), 2);
    private static final String RELATIVE_PATH = "10/7/2/artifact.raw";

    @TempDir
    Path storeDir;

    @Mock
    private JobArtifactRepo artifactRepo;
    @Mock
    private JobPlanRepo jobPlanRepo;
    @Mock
    private MultipartFile file;
    @Captor
    private ArgumentCaptor<List<DotenvReport>> reports;

    private ArtifactService service() {
        return service(DataSize.ofMegabytes(1));
    }

    private ArtifactService service(DataSize maxBytes) {
        return new ArtifactService(
                new JobArtifactProps(storeDir.toString(), 3600, maxBytes),
                artifactRepo, jobPlanRepo
        );
    }

    private static ArtifactMetadata metadata() {
        return ArtifactMetadata.builder()
                .size(9)
                .attempt(STUB)
                .filename("report.zip")
                .build();
    }

    private static JobSpec specWithoutArtifacts() {
        return spec(null);
    }

    private static JobSpec specWithDotenvReport(String path) {
        return spec(ArtifactsSpec.builder()
                .reports(Map.of(ArtifactsSpec.ReportKind.DOTENV, (Serializable) List.of(path)))
                .build());
    }

    private static JobSpec spec(ArtifactsSpec artifacts) {
        return JobSpec.builder()
                .name("build")
                .image(DefaultSpec.Defaults.IMAGE)
                .services(DefaultSpec.Defaults.SERVICES)
                .tags(DefaultSpec.Defaults.TAGS)
                .timeout(DefaultSpec.Defaults.TIMEOUT)
                .retry(DefaultSpec.Defaults.RETRY)
                .idTokens(DefaultSpec.Defaults.ID_TOKENS)
                .beforeScript(DefaultSpec.Defaults.BEFORE_SCRIPT)
                .afterScript(DefaultSpec.Defaults.AFTER_SCRIPT)
                .hooks(DefaultSpec.Defaults.HOOKS)
                .interruptible(DefaultSpec.Defaults.INTERRUPTIBLE)
                .artifacts(artifacts)
                .build();
    }

    private static byte[] zipWith(String entryName, String content) throws IOException {
        var out = new ByteArrayOutputStream();
        try (var zip = new ZipOutputStream(out)) {
            zip.putNextEntry(new ZipEntry(entryName));
            zip.write(content.getBytes(StandardCharsets.UTF_8));
            zip.closeEntry();
        }
        return out.toByteArray();
    }

    private Path storedArtifact() {
        return storeDir.resolve("10").resolve("7").resolve("2").resolve("artifact.raw");
    }

    @Test
    void storeWritesThePayloadAndAMetadataSidecar() throws IOException {
        var payload = zipWith("build.env", "FOO=bar");
        when(file.getInputStream()).thenReturn(new ByteArrayInputStream(payload));
        when(jobPlanRepo.requireSpecBy(any())).thenReturn(specWithoutArtifacts());

        service().store(metadata(), file);

        assertArrayEquals(payload, Files.readAllBytes(storedArtifact()));
        assertTrue(Files.readString(storedArtifact().getParent().resolve(".metadata.json"))
                .contains("report.zip"));
    }

    @Test
    void storeRecordsTheRowWithTheStoreRelativePathAndTheDotenvReports() throws IOException {
        when(file.getInputStream()).thenReturn(new ByteArrayInputStream(zipWith("build.env", "FOO=bar")));
        when(jobPlanRepo.requireSpecBy(any())).thenReturn(specWithDotenvReport("build.env"));

        service().store(metadata(), file);

        verify(artifactRepo).create(eq(STUB), eq(metadata()), eq(RELATIVE_PATH), reports.capture());
        var captured = reports.getValue();
        assertEquals(1, captured.size());
        assertEquals("build.env", captured.getFirst().path());
    }

    @Test
    void storeRecordsNoDotenvReportsWhenTheSpecDeclaresNone() throws IOException {
        when(file.getInputStream()).thenReturn(new ByteArrayInputStream(zipWith("build.env", "FOO=bar")));
        when(jobPlanRepo.requireSpecBy(any())).thenReturn(specWithoutArtifacts());

        service().store(metadata(), file);

        verify(artifactRepo).create(eq(STUB), eq(metadata()), eq(RELATIVE_PATH), eq(List.of()));
    }

    @Test
    void storeRejectsAnArtifactBeyondTheConfiguredLimit() {
        when(file.getSize()).thenReturn(9L);

        assertThatThrownBy(() -> service(DataSize.ofBytes(8)).store(metadata(), file))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Artifact exceeds the size limit");

        assertFalse(Files.exists(storedArtifact()));
    }

    @Test
    void requireReturnsTheValidatedDownload() throws IOException {
        when(artifactRepo.require(STUB)).thenReturn(artifact("report 1.zip"));
        var dir = storedArtifact().getParent();
        Files.createDirectories(dir);
        Files.writeString(storedArtifact(), "zip-bytes");

        var download = service().require(STUB);

        assertEquals(storedArtifact(), download.path());
        assertEquals("report 1.zip", download.fileName());
        assertEquals(9, download.size());
    }

    @Test
    void requireReportsAMissingStoredFile() {
        when(artifactRepo.require(STUB)).thenReturn(artifact("report.zip"));

        assertThatThrownBy(() -> service().require(STUB))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Artifacts not found for job: 100");
    }

    @Test
    void requireRejectsAStoredPathThatEscapesTheStoreDir() {
        when(artifactRepo.require(STUB)).thenReturn(artifact("report.zip", "../outside/artifact.raw"));

        assertThatThrownBy(() -> service().require(STUB))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Artifacts not found for job: 100");
    }

    private static JobArtifactPO artifact(String fileName) {
        return artifact(fileName, RELATIVE_PATH);
    }

    private static JobArtifactPO artifact(String fileName, String storePath) {
        var po = new JobArtifactPO();
        po.setJobId(100L);
        po.setStorePath(storePath);
        po.setFileName(fileName);
        return po;
    }
}
