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
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.util.unit.DataSize;
import org.tabletest.junit.TableTest;

import org.febit.libci.platform.common.domain.stub.JobAttemptStub;
import org.febit.libci.platform.common.domain.stub.JobStub;
import org.febit.libci.platform.runner.coordinator.component.WorkflowHeartbeat;
import org.febit.libci.platform.runner.coordinator.config.JobTraceProps;
import org.febit.libci.platform.runner.coordinator.util.ContentRange;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class TraceServiceTest {

    @TempDir
    Path storeDir;

    @Mock
    private WorkflowHeartbeat heartbeat;

    private TraceService service(long maxBytes) {
        return new TraceService(
                new JobTraceProps(storeDir.toString(), 1, DataSize.ofBytes(maxBytes)),
                heartbeat
        );
    }

    private static JobAttemptStub stub() {
        return JobAttemptStub.of(JobStub.of(10L, 1, 7), 2);
    }

    private static byte[] bytesOf(String text) {
        return text.getBytes(StandardCharsets.UTF_8);
    }

    private Path traceFile() {
        return storeDir.resolve("10").resolve("7-2.log");
    }

    @Test
    void patchAppendsTheChunkAtTheGivenOffset() throws IOException {
        var service = service(1024);

        var first = assertInstanceOf(TracePatchResult.Appended.class,
                service.patch(stub(), new ContentRange(0, 4), bytesOf("hello")));
        assertEquals(5, first.nextOffset());
        var second = assertInstanceOf(TracePatchResult.Appended.class,
                service.patch(stub(), new ContentRange(5, 9), bytesOf("world")));
        assertEquals(10, second.nextOffset());

        assertEquals("helloworld", Files.readString(traceFile()));
        // Every chunk heartbeats the job, so a long upload keeps the attempt alive.
        verify(heartbeat, times(2)).job(stub());
    }

    @Test
    void patchReportsTheRangeCoveringTheWrittenChunk() throws IOException {
        var service = service(1024);

        service.patch(stub(), new ContentRange(0, 4), bytesOf("hello"));
        var result = assertInstanceOf(TracePatchResult.Appended.class,
                service.patch(stub(), new ContentRange(5, 6), bytesOf("hi")));

        // The next offset is also the Range end the runner resumes from.
        assertEquals(7, result.nextOffset());
    }

    @Test
    void patchReplaysIdenticalBytesWithoutGrowingTheFile() throws IOException {
        var service = service(1024);
        service.patch(stub(), new ContentRange(0, 4), bytesOf("hello"));

        var result = assertInstanceOf(TracePatchResult.Appended.class,
                service.patch(stub(), new ContentRange(0, 4), bytesOf("hello")));

        assertEquals(5, result.nextOffset());
        assertEquals("hello", Files.readString(traceFile()));
    }

    @Test
    void patchAppendsOnlyTheTailOfAPartialReplay() throws IOException {
        var service = service(1024);
        service.patch(stub(), new ContentRange(0, 4), bytesOf("hello"));

        var result = assertInstanceOf(TracePatchResult.Appended.class,
                service.patch(stub(), new ContentRange(3, 10), bytesOf("lo world")));

        assertEquals(11, result.nextOffset());
        assertEquals("hello world", Files.readString(traceFile()));
    }

    @Test
    void stateOfReadsSizeAndCrc32InOnePass() throws IOException {
        var service = service(1024);
        assertEquals(new TraceService.StoredTrace(0, "crc32:00000000"), service.stateOf(stub()));

        service.patch(stub(), new ContentRange(0, 4), bytesOf("hello"));

        assertEquals(new TraceService.StoredTrace(5, "crc32:3610a686"), service.stateOf(stub()));
    }

    @Test
    void resetDiscardsTheStoredTrace() throws IOException {
        var service = service(1024);
        service.patch(stub(), new ContentRange(0, 4), bytesOf("hello"));

        service.reset(stub());

        assertEquals(new TraceService.StoredTrace(0, "crc32:00000000"), service.stateOf(stub()));
    }

    @TableTest("""
            Scenario                      | patchStart | patchText
            chunk repeats different bytes | 0          | HELLO
            chunk starts past stored      | 9          | hi
            """)
    void patchAnswersAnOffsetThatDoesNotContinueTheStoredBytes(int patchStart, String patchText) throws IOException {
        var service = service(1024);
        var stored = bytesOf("hello");
        service.patch(stub(), new ContentRange(0, stored.length - 1), stored);

        var result = assertInstanceOf(TracePatchResult.RangeMismatch.class, service.patch(stub(),
                new ContentRange(patchStart, patchStart + patchText.length() - 1), bytesOf(patchText)));

        // The runner rewinds to the stored size and resends: no bytes lost, none duplicated.
        assertEquals(stored.length, result.storedSize());
        assertEquals(patchStart, result.requestedStart());
        assertEquals("hello", Files.readString(traceFile()));
    }

    @Test
    void patchRejectsRangesBeyondTheLimit() {
        assertThatThrownBy(() -> service(4).patch(stub(), new ContentRange(0, 4), bytesOf("hello")))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Trace offset exceeds limit");

        assertFalse(Files.exists(traceFile()));
    }

    @Test
    void patchAcceptsARangeEndingExactlyAtTheLimit() throws IOException {
        service(5).patch(stub(), new ContentRange(0, 4), bytesOf("hello"));

        assertEquals("hello", Files.readString(traceFile()));
    }

    @Test
    void patchRejectsAChunkWhoseLengthDisagreesWithTheRange() {
        assertThatThrownBy(() -> service(1024).patch(stub(), new ContentRange(0, 9), bytesOf("hello")))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("does not match range");

        assertFalse(Files.exists(traceFile()));
    }
}
