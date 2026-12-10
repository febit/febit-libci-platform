/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.api;

import org.febit.lang.protocol.BusinessException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.multipart.MultipartFile;

import org.febit.libci.platform.common.domain.stub.JobAttemptStub;
import org.febit.libci.platform.common.domain.stub.JobStub;
import org.febit.libci.platform.runner.coordinator.service.ArtifactService;
import org.febit.libci.platform.runner.coordinator.service.JobAuthing;

import jakarta.servlet.ServletOutputStream;
import jakarta.servlet.WriteListener;
import jakarta.servlet.http.HttpServletResponse;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class JobArtifactApiTest {

    private static final long JOB_ID = 10L;
    private static final JobAttemptStub STUB = JobAttemptStub.of(JobStub.of(JOB_ID, 1, 7), 2);

    @TempDir
    Path storeDir;

    @Mock
    private ArtifactService service;
    @Mock
    private JobAuthing jobAuthing;
    @Mock
    private HttpServletResponse response;

    @InjectMocks
    private JobArtifactApi api;

    @Test
    void uploadRejectsOverlongFilenameBeforeAnySideEffect() {
        var file = mock(MultipartFile.class);
        when(file.getOriginalFilename()).thenReturn("a".repeat(256));

        assertThatThrownBy(() -> api.upload(JOB_ID, null, null, null, file))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Artifact filename exceeds 255 characters");

        verifyNoInteractions(jobAuthing, service);
    }

    @Test
    void uploadRejectsMissingFilenameBeforeAnySideEffect() {
        var file = mock(MultipartFile.class);
        when(file.getOriginalFilename()).thenReturn(null);

        assertThatThrownBy(() -> api.upload(JOB_ID, null, null, null, file))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Artifact filename is required");

        verifyNoInteractions(jobAuthing, service);
    }

    @Test
    void downloadStreamsTheStoredFileWithHeaders() throws IOException {
        var stored = storeDir.resolve("artifact.raw");
        Files.writeString(stored, "zip-bytes");
        when(jobAuthing.verify(JOB_ID)).thenReturn(STUB);
        when(service.require(STUB)).thenReturn(new ArtifactService.Download(stored, "report 1.zip", 9));
        var body = new ByteArrayOutputStream();
        when(response.getOutputStream()).thenReturn(collecting(body));

        api.download(JOB_ID, false);

        verify(response).addHeader("Content-Type", "application/zip");
        // A space must be %20; the '+' of form encoding would land in the file name.
        verify(response).addHeader("Content-Disposition", "attachment; filename=\"report%201.zip\"");
        verify(response).addHeader("Content-Length", "9");
        assertEquals("zip-bytes", body.toString(StandardCharsets.UTF_8));
    }

    @Test
    void downloadIgnoresAWriteFailureAfterTheResponseIsCommitted() throws IOException {
        var stored = storeDir.resolve("artifact.raw");
        Files.writeString(stored, "zip-bytes");
        when(jobAuthing.verify(JOB_ID)).thenReturn(STUB);
        when(service.require(STUB)).thenReturn(new ArtifactService.Download(stored, "report.zip", 9));
        when(response.getOutputStream()).thenReturn(failing());
        when(response.isCommitted()).thenReturn(true);

        api.download(JOB_ID, null);

        verify(response).addHeader("Content-Type", "application/zip");
    }

    private static ServletOutputStream collecting(ByteArrayOutputStream sink) {
        return new ServletOutputStream() {
            @Override
            public void write(int b) {
                sink.write(b);
            }

            @Override
            public boolean isReady() {
                return true;
            }

            @Override
            public void setWriteListener(WriteListener listener) {
            }
        };
    }

    private static ServletOutputStream failing() {
        return new ServletOutputStream() {
            @Override
            public void write(int b) throws IOException {
                throw new IOException("Broken pipe");
            }

            @Override
            public boolean isReady() {
                return true;
            }

            @Override
            public void setWriteListener(WriteListener listener) {
            }
        };
    }
}
