/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.realtime.trace;

import org.febit.lang.jackson.JacksonUtils;
import org.springframework.context.SmartLifecycle;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import org.febit.libci.platform.common.annotation.VisibleForTesting;
import org.febit.libci.platform.common.app.AppLifecyclePhases;
import org.febit.libci.platform.common.domain.job.JobTracePaths;
import org.febit.libci.platform.console.config.JobTraceProps;
import org.febit.libci.platform.console.model.job.JobAttemptRef;
import org.febit.libci.platform.console.model.sse.TraceSseFrame;
import org.febit.libci.platform.console.repository.JobAttemptRepo;

import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

import jakarta.annotation.PreDestroy;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.locks.ReentrantLock;

import static org.febit.lang.util.Defaults.nvl;

@Slf4j
@Service
public class JobTraceService implements SmartLifecycle {

    public static final int MAX_LIMIT = 1000;
    public static final String DEFAULT_LIMIT = "500";
    public static final long SSE_TIMEOUT_MS = TimeUnit.MINUTES.toMillis(30);
    public static final String BEFORE_AFTER_EXCLUSIVE = "before and after are mutually exclusive";

    public static int clampLimit(int limit) {
        return Math.clamp(limit, 1, MAX_LIMIT);
    }

    private static final long HEARTBEAT_INTERVAL_SECONDS = 30;

    private static final long STATUS_CHECK_INTERVAL_NANOS = TimeUnit.SECONDS.toNanos(1);

    private final JobTraceProps props;
    private final JobAttemptRepo jobAttemptRepo;
    private final JobTraceWatcher watcher;

    private final ScheduledExecutorService ticker = Executors.newSingleThreadScheduledExecutor(
            Thread.ofPlatform()
                    .name("job-trace-tick")
                    .daemon()
                    .factory()
    );

    // Never run session I/O on the ticker thread: a slow client would stall every session.
    private final ExecutorService slices = Executors.newThreadPerTaskExecutor(
            Thread.ofVirtual()
                    .name("job-trace-slice")
                    .factory()
    );

        private final Map<Path, Set<TraceSession>> byPath = new ConcurrentHashMap<>();

    private volatile boolean running;

    public JobTraceService(JobTraceProps props, JobAttemptRepo jobAttemptRepo) {
        this.props = props;
        this.jobAttemptRepo = jobAttemptRepo;
        this.watcher = new JobTraceWatcher(Path.of(props.storeDir()), this::onFileChanged);
    }

    private static void closeQuietly(SseEmitter emitter) {
        try {
            emitter.complete();
        } catch (IllegalStateException e) {
            log.debug("[Trace] Emitter already complete: {}", emitter, e);
        }
    }

    @Override
    public void start() {
        running = true;
        watcher.start();
        ticker.scheduleAtFixedRate(
                this::heartbeatTick, HEARTBEAT_INTERVAL_SECONDS, HEARTBEAT_INTERVAL_SECONDS, TimeUnit.SECONDS
        );
        ticker.scheduleAtFixedRate(
                this::sliceTick, props.sliceIntervalMillis(), props.sliceIntervalMillis(), TimeUnit.MILLISECONDS
        );
    }

    @Override
    public void stop() {
        running = false;
        stopWorkers();
        shutdownEmitters(true);
        watcher.stop();
    }

    @Override
    public boolean isRunning() {
        return running;
    }

    @Override
    public int getPhase() {
        return AppLifecyclePhases.REALTIME_SHUTDOWN;
    }

    @PreDestroy
    public void destroy() {
        stopWorkers();
        shutdownEmitters(false);
        watcher.stop();
    }

    private void stopWorkers() {
        ticker.shutdownNow();
        slices.shutdownNow();
    }

    private void shutdownEmitters(boolean notify) {
        for (var subs : byPath.values()) {
            for (var ts : subs) {
                if (notify) {
                    sendUnavailable(ts.emitter);
                }
                closeQuietly(ts.emitter);
            }
        }
        byPath.clear();
    }

    private void sendUnavailable(SseEmitter emitter) {
        try {
            emitter.send(SseEmitter.event()
                    .name(TraceSseFrame.EVENT_SERVER_UNAVAILABLE)
                    .data(JacksonUtils.jsonify(Map.of("reason", "server unavailable")))
            );
        } catch (IOException | IllegalStateException e) {
            log.debug("[Trace] Failed to send server_unavailable, connection likely closed: {}", emitter, e);
        }
    }

    private void reject(SseEmitter emitter) {
        sendUnavailable(emitter);
        closeQuietly(emitter);
    }

    public void follow(long jobId, int attempt, long after, int limit, SseEmitter emitter) {
        if (!running) {
            log.debug("[Trace] Follow rejected: service not running jobId={} attempt={}", jobId, attempt);
            reject(emitter);
            return;
        }
        var ref = JobAttemptRef.of(jobId, attempt);
        var path = pathOf(jobId, attempt);
        if (path == null) {
            log.debug("[Trace] Follow rejected: attempt not found jobId={} attempt={}", jobId, attempt);
            reject(emitter);
            return;
        }
        var limit0 = clampLimit(limit);
        var ts = new TraceSession(ref, path, Math.max(after, 1), Math.max(0, fileSize(path)), limit0, emitter);
        emitter.onCompletion(() -> remove(ts));
        emitter.onError(_ -> remove(ts));
        emitter.onTimeout(() -> remove(ts));

        try {
            pushFirst(ts);
        } catch (RuntimeException e) {
            detach(ts);
            throw e;
        }

        attach(ts);
        log.debug("[Trace] Follow started jobId={} attempt={} after={} limit={} file={}",
                jobId, attempt, after, limit0, path);

        if (ts.removed.get()) {
            dropFromBucket(ts);
            return;
        }
        if (!running) {
            detach(ts);
            reject(emitter);
        }
    }

    private void pushFirst(TraceSession ts) {
        if (fileSize(ts.path) <= 0) {
            return;
        }
        var finished = isFinished(ts);
        // The reader works in 0-based indexes; the wire uses 1-based line numbers.
        var chunk = LogTailReader.readFromLine(ts.path, ts.nextLine - 1, ts.limit, finished);
        if (chunk.readFailed()) {
            return;
        }
        if (chunk.lines().isEmpty() && chunk.lineOffset() > chunk.totalLines()) {
            // Realign a cursor past EOF, or every later slice is numbered from the bogus cursor.
            ts.nextLine = chunk.totalLines() + 1;
        }
        long startLine = chunk.lineOffset() + 1;
        deliver(ts, chunk, startLine, startLine > 1 ? startLine : null, chunk.truncated(), finished);
    }

    private void onFileChanged(Path path) {
        var subs = byPath.get(path);
        if (subs == null) {
            return;
        }
        for (var ts : List.copyOf(subs)) {
            dispatch(() -> sliceSafely(ts));
        }
    }

    @VisibleForTesting
    int activeSessions() {
        int count = 0;
        for (var subs : byPath.values()) {
            count += subs.size();
        }
        return count;
    }

    private void sliceTick() {
        // A throwable escaping this task would cancel all future ticks.
        try {
            for (var subs : byPath.values()) {
                for (var ts : subs) {
                    dispatch(() -> sliceSafely(ts));
                }
            }
        } catch (Throwable e) {
            log.error("[Trace] Slice tick failed", e);
        }
    }

    private void dispatch(Runnable task) {
        try {
            slices.execute(task);
        } catch (RejectedExecutionException e) {
            log.warn("[Trace] Slice task rejected", e);
        }
    }

    private void sliceSafely(TraceSession ts) {
        try {
            sliceOne(ts);
        } catch (RuntimeException e) {
            log.warn("[Trace] Failed to slice trace jobId={} attempt={}", ts.jobId, ts.attempt, e);
        }
    }

    private void sliceOne(TraceSession ts) {
        if (!ts.slicing.tryLock()) {
            return;
        }
        try {
            var size = fileSize(ts.path);
            if (size < 0) {
                return;
            }
            if (ts.byteOffset > size) {
                ts.byteOffset = 0;
                ts.nextLine = 1;
            }
            var finished = isFinished(ts);
            var chunk = LogTailReader.readTail(
                    ts.path, LogTailReader.countLines(ts.path), ts.byteOffset, ts.limit, finished
            );
            deliver(ts, chunk, ts.nextLine, null, chunk.lines().size() >= ts.limit, finished);
        } finally {
            ts.slicing.unlock();
        }
    }

    private void deliver(
            TraceSession ts,
            LogTailReader.ReadResult chunk,
            long startLine,
            @Nullable Long nextBefore,
            boolean truncated,
            boolean finished
    ) {
        if (chunk.readFailed()) {
            return;
        }
        ts.byteOffset = chunk.nextByteOffset();
        var lines = chunk.lines();
        if (lines.isEmpty()) {
            if (finished) {
                finish(ts);
            }
            return;
        }
        // An unterminated trailing line is still written: keep its number.
        long nextAfter = startLine + lines.size();
        ts.nextLine = chunk.lastLineComplete() ? nextAfter : nextAfter - 1;
        var page = new TracePage(
                lines,
                startLine,
                nextAfter,
                nextBefore,
                chunk.totalLines(),
                truncated,
                chunk.lastLineComplete(),
                finished
        );
        send(ts, TraceSseFrame.EVENT_TRACE, page);
        if (finished) {
            finish(ts);
        }
    }

    private void finish(TraceSession ts) {
        if (!ts.finished.compareAndSet(false, true)) {
            return;
        }
        send(ts, TraceSseFrame.EVENT_FINISHED, new TraceSseFrame.FinishedPayload(ts.jobId));
        remove(ts);
    }

    private void heartbeatTick() {
        try {
            for (var subs : byPath.values()) {
                for (var ts : subs) {
                    dispatch(() -> send(ts, TraceSseFrame.EVENT_HEARTBEAT, Map.of()));
                }
            }
        } catch (Throwable e) {
            log.error("[Trace] Heartbeat tick failed", e);
        }
    }

    private void send(TraceSession ts, String event, Object data) {
        try {
            ts.emitter.send(SseEmitter.event()
                    .name(event)
                    .data(JacksonUtils.jsonify(data))
            );
        } catch (IOException | IllegalStateException e) {
            log.debug("[Trace] Failed to send sse event {}, removing session jobId={}", event, ts.jobId, e);
            remove(ts);
        }
    }

    private void remove(TraceSession ts) {
        if (!detach(ts)) {
            return;
        }
        log.debug("[Trace] Follow ended jobId={} attempt={} finished={}",
                ts.jobId, ts.attempt, ts.finished.get());
        if (!ts.finished.get()) {
                        send(ts, TraceSseFrame.EVENT_TERMINATED, new TraceSseFrame.TerminatedPayload(ts.jobId));
        }
        closeQuietly(ts.emitter);
    }

    private void attach(TraceSession ts) {
        byPath.compute(ts.path, (_, subs) -> {
            var next = nvl(subs, () -> ConcurrentHashMap.<TraceSession>newKeySet());
            next.add(ts);
            return next;
        });
    }

    /**
     * Claims removal before teardown so closing stays idempotent; later callers must be no-ops.
     */
    private boolean detach(TraceSession ts) {
        if (!ts.removed.compareAndSet(false, true)) {
            return false;
        }
        dropFromBucket(ts);
        return true;
    }

    private void dropFromBucket(TraceSession ts) {
        byPath.computeIfPresent(ts.path, (_, subs) -> {
            subs.remove(ts);
            return subs.isEmpty() ? null : subs;
        });
    }

        private boolean isFinished(TraceSession ts) {
        var now = System.nanoTime();
        if (now - ts.statusCheckedAt < STATUS_CHECK_INTERVAL_NANOS) {
            return false;
        }
        ts.statusCheckedAt = now;
        return isFinished(ts.jobId, ts.attempt);
    }

    private boolean isFinished(long jobId, int attempt) {
        var status = jobAttemptRepo.findStatusByJobIdAndAttempt(jobId, attempt);
        return status != null && status.isTerminal();
    }

    private long fileSize(Path path) {
        // The runner creates the trace file only once the job starts, so an absent file is a normal state.
        if (!Files.exists(path)) {
            return -1;
        }
        try {
            return Files.size(path);
        } catch (NoSuchFileException e) {
            // Vanished between the check and the stat (cleanup, rotation): same state as absent.
            return -1;
        } catch (IOException e) {
            log.warn("[Trace] Failed to stat trace file {}", path, e);
            return -1;
        }
    }

    @Nullable
    private Path pathOf(long jobId, int attempt) {
        var po = jobAttemptRepo.findByJobIdAndAttempt(jobId, attempt);
        if (po == null) {
            return null;
        }
        return JobTracePaths.of(Path.of(props.storeDir()), po.getPipelineId(), po.getJobIid(), attempt);
    }

    public TracePage page(long jobId, int attempt, @Nullable Long before, @Nullable Long after, int limit) {
        var path = pathOf(jobId, attempt);
        if (path == null || !Files.exists(path)) {
            return TracePage.empty(0, isFinished(jobId, attempt));
        }
        var limit0 = clampLimit(limit);
        var finished = isFinished(jobId, attempt);
        long total = LogTailReader.countLines(path);
        if (before != null) {
            // `before` is the 1-based line number to read up to, exclusive.
            var page = LogTailReader.readBackward(path, total, Math.clamp(before - 1, 0, total), limit0);
            return toPage(page, finished, false);
        }
        if (after != null) {
            // `after` is the 1-based line number to start at, inclusive.
            var page = LogTailReader.readForward(path, total, Math.clamp(after - 1, 0, total), limit0);
            return toPage(page, finished, page.hasMore());
        }
        var tail = LogTailReader.readBackward(path, total, total, limit0);
        return toPage(tail, finished, false);
    }

    private TracePage toPage(LogTailReader.ReadResult r, boolean finished, boolean truncated) {
        long startLine = r.lineOffset() + 1;
        return new TracePage(
                r.lines(),
                startLine,
                startLine + r.lines().size(),
                startLine > 1 ? startLine : null,
                r.totalLines(),
                truncated,
                r.lastLineComplete(),
                finished
        );
    }

    private static final class TraceSession {
        final long jobId;
        final int attempt;
        final Path path;
        final int limit;
        final SseEmitter emitter;
        /**
         * Serializes cursor movement: slice tick, watcher and initial backfill all move it.
         */
        final ReentrantLock slicing = new ReentrantLock();

        final AtomicBoolean finished = new AtomicBoolean();
        final AtomicBoolean removed = new AtomicBoolean();

        /**
         * 1-based; the reader converts it to a 0-based index.
         */
        long nextLine;
        long byteOffset;
        long statusCheckedAt;

        TraceSession(JobAttemptRef ref, Path path, long nextLine, long byteOffset, int limit, SseEmitter emitter) {
            this.jobId = ref.jobId();
            this.attempt = ref.attempt();
            this.path = path;
            this.nextLine = nextLine;
            this.byteOffset = byteOffset;
            this.limit = limit;
            this.emitter = emitter;
        }
    }
}
