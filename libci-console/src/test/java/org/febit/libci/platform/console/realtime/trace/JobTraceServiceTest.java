/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.realtime.trace;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import org.febit.libci.platform.common.domain.job.JobAttemptStatus;
import org.febit.libci.platform.console.config.JobTraceProps;
import org.febit.libci.platform.console.repository.JobAttemptRepo;
import org.febit.libci.platform.jmodel.po.JobAttemptPO;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class JobTraceServiceTest {

    private static final long JOB_ID = 1078L;
    private static final int ATTEMPT = 1;
    private static final long PIPELINE_ID = 1029L;
    private static final int JOB_IID = 1;
    private static final long SLICE_INTERVAL_MS = 50L;

    @TempDir
    Path tempDir;

    private JobTraceService service;

    private static JobAttemptRepo attemptRepo(JobAttemptStatus status) {
        var po = new JobAttemptPO();
        po.setPipelineId(PIPELINE_ID);
        po.setJobIid(JOB_IID);

        var repo = mock(JobAttemptRepo.class);
        when(repo.findByJobIdAndAttempt(JOB_ID, ATTEMPT)).thenReturn(po);
        when(repo.findStatusByJobIdAndAttempt(JOB_ID, ATTEMPT)).thenReturn(status);
        return repo;
    }

    private static List<String> texts(TracePage page) {
        return page.lines().stream().map(TraceLine::text).toList();
    }

    private static Runnable completionOf(SseEmitter emitter) {
        var callback = new AtomicReference<Runnable>();
        doAnswer(invocation -> {
            callback.set(invocation.getArgument(0));
            return null;
        }).when(emitter).onCompletion(any());
        return () -> {
            var runnable = callback.get();
            assertNotNull(runnable);
            runnable.run();
        };
    }

    @AfterEach
    void tearDown() {
        service.destroy();
    }

    private JobTraceService newService() {
        return newService(mock(JobAttemptRepo.class));
    }

    private JobTraceService newService(JobAttemptRepo repo) {
        service = new JobTraceService(
                new JobTraceProps(tempDir.toString(), SLICE_INTERVAL_MS),
                repo
        );
        service.start();
        return service;
    }

    /**
     * Must match the writer layout: {@code storeDir/<pipelineId>/<jobIid>-<attempt>.log}.
     */
    private Path writeLog(String content) throws IOException {
        var file = tempDir.resolve(String.valueOf(PIPELINE_ID)).resolve(JOB_IID + "-" + ATTEMPT + ".log");
        Files.createDirectories(file.getParent());
        Files.writeString(file, content, StandardCharsets.UTF_8);
        return file;
    }

    @Test
    void stopNotifiesUnavailableAndClosesAllSubscribers() throws IOException {
        var service = newService();
        var emitter = mock(SseEmitter.class);
        service.follow(1L, 2, 0, 100, emitter);

        service.stop();

        assertFalse(service.isRunning());
        verify(emitter).send(any(SseEmitter.SseEventBuilder.class));
        verify(emitter).complete();
    }

    @Test
    void followDuringShutdownSendsUnavailableAndRejects() throws IOException {
        var service = newService();
        service.stop();

        var emitter = mock(SseEmitter.class);
        service.follow(1L, 2, 0, 100, emitter);

        verify(emitter).send(any(SseEmitter.SseEventBuilder.class));
        verify(emitter).complete();
        assertFalse(service.isRunning());
    }

    @Test
    void stopThenDestroyIsIdempotent() throws IOException {
        var service = newService();
        var emitter = mock(SseEmitter.class);
        service.follow(1L, 2, 0, 100, emitter);

        service.stop();
        service.destroy();

        verify(emitter).send(any(SseEmitter.SseEventBuilder.class));
        verify(emitter).complete();
    }

    @Test
    void pageReadsFileResolvedByPipelineIdAndJobIid() throws IOException {
        service = newService(attemptRepo(JobAttemptStatus.SUCCESS));
        writeLog("line one\nline two\nline three\n");

        var page = service.page(JOB_ID, ATTEMPT, null, null, 200);

        assertThat(page.lines()).hasSize(3);
        assertEquals(3, page.totalLines());
        assertTrue(page.finished());
    }

    @Test
    void pageNumberingIgnoresCarriageReturns() throws IOException {
        service = newService(attemptRepo(JobAttemptStatus.SUCCESS));
        writeLog("a\r\u001B[0K\nb\nc\n");

        var page = service.page(JOB_ID, ATTEMPT, null, null, 200);

        assertThat(texts(page)).containsExactly("a\r\u001B[0K\n", "b\n", "c\n");
        assertEquals(3, page.totalLines());
        assertEquals(1L, page.startLine());
    }

    @Test
    void pageWalksUpWithoutSkippingLines() throws IOException {
        service = newService(attemptRepo(JobAttemptStatus.SUCCESS));
        writeLog("a\nb\nc\nd\ne\n");

        var latest = service.page(JOB_ID, ATTEMPT, null, null, 3);

        assertThat(texts(latest)).containsExactly("c\n", "d\n", "e\n");
        assertEquals(3L, latest.nextBefore());

        var older = service.page(JOB_ID, ATTEMPT, latest.nextBefore(), null, 3);

        assertThat(texts(older)).containsExactly("a\n", "b\n");
        assertNull(older.nextBefore());
    }

    @Test
    void pageAfterCursorDoesNotRepeatLines() throws IOException {
        service = newService(attemptRepo(JobAttemptStatus.SUCCESS));
        writeLog("a\nb\nc\nd\ne\n");

        var first = service.page(JOB_ID, ATTEMPT, null, 1L, 2);
        assertThat(texts(first)).containsExactly("a\n", "b\n");
        assertEquals(3, first.nextAfter());
        assertTrue(first.truncated());

        var next = service.page(JOB_ID, ATTEMPT, null, first.nextAfter(), 2);

        assertThat(texts(next)).containsExactly("c\n", "d\n");
        assertEquals(5, next.nextAfter());
        assertTrue(next.truncated());

        var last = service.page(JOB_ID, ATTEMPT, null, next.nextAfter(), 2);
        assertThat(texts(last)).containsExactly("e\n");
        assertFalse(last.truncated());
    }

    @Test
    void closeReleasesSession() throws IOException {
        service = newService(attemptRepo(JobAttemptStatus.RUNNING));
        writeLog("a\n");
        var emitter = mock(SseEmitter.class);
        var completion = completionOf(emitter);
        service.follow(JOB_ID, ATTEMPT, 0, 100, emitter);

        assertEquals(1, service.activeSessions());

        completion.run();

        assertEquals(0, service.activeSessions());
    }

    @Test
    void repeatedCloseIsIdempotent() throws IOException {
        service = newService(attemptRepo(JobAttemptStatus.RUNNING));
        writeLog("a\n");
        var emitter = mock(SseEmitter.class);
        var completion = completionOf(emitter);
        service.follow(JOB_ID, ATTEMPT, 0, 100, emitter);

        completion.run();
        completion.run();

        assertEquals(0, service.activeSessions());
    }

    @Test
    void failedFollowLeavesNoSession() throws IOException {
        var repo = attemptRepo(JobAttemptStatus.RUNNING);
        when(repo.findStatusByJobIdAndAttempt(JOB_ID, ATTEMPT)).thenThrow(new IllegalStateException("boom"));
        service = newService(repo);
        writeLog("a\n");
        var emitter = mock(SseEmitter.class);

        assertThrows(IllegalStateException.class, () -> service.follow(JOB_ID, ATTEMPT, 0, 100, emitter));

        assertEquals(0, service.activeSessions());
        service.stop();
        verify(emitter, never()).complete();
    }

    @Test
    void followAtEndOfFilePushesNothing() throws IOException {
        service = newService(attemptRepo(JobAttemptStatus.RUNNING));
        writeLog("a\nb\nc\nd\ne\n");
        var emitter = mock(SseEmitter.class);

        service.follow(JOB_ID, ATTEMPT, 6, 200, emitter);

        verify(emitter, never()).send(any(SseEmitter.SseEventBuilder.class));
    }

    @Test
    void pageForTraceFileNotYetWrittenIsEmpty() {
        service = newService(attemptRepo(JobAttemptStatus.RUNNING));

        var page = service.page(JOB_ID, ATTEMPT, null, null, 200);

        assertThat(page.lines()).isEmpty();
        assertEquals(1, page.startLine());
        assertEquals(0, page.totalLines());
        assertFalse(page.finished());
    }

    /**
     * The runner writes the trace file only when the job starts; the gap must not break the follow.
     */
    @Test
    void followKeepsSlicingAfterTheTraceFileAppears() throws IOException {
        service = newService(attemptRepo(JobAttemptStatus.RUNNING));
        var emitter = mock(SseEmitter.class);

        service.follow(JOB_ID, ATTEMPT, 0, 200, emitter);
        assertEquals(1, service.activeSessions());

        writeLog("first line\n");

        verify(emitter, timeout(2000)).send(any(SseEmitter.SseEventBuilder.class));
    }
}
