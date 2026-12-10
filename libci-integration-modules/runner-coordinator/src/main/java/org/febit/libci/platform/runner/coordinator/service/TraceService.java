/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.service;

import org.febit.boot.util.Errors;
import org.springframework.stereotype.Service;

import org.febit.libci.platform.common.domain.job.JobTracePaths;
import org.febit.libci.platform.common.domain.stub.JobAttemptStub;
import org.febit.libci.platform.runner.coordinator.component.WorkflowHeartbeat;
import org.febit.libci.platform.runner.coordinator.config.JobTraceProps;
import org.febit.libci.platform.runner.coordinator.util.ContentRange;
import org.febit.libci.platform.runner.coordinator.util.RunnerErrors;

import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Locale;
import java.util.zip.CRC32;


@Slf4j
@Service
@lombok.RequiredArgsConstructor
public class TraceService {

    public record StoredTrace(long size, String checksum) {
    }

    private final JobTraceProps props;
    private final WorkflowHeartbeat heartbeat;

    private Path traceFile(JobAttemptStub attempt) throws IOException {
        var path = JobTracePaths.of(Path.of(props.storeDir()), attempt.pipelineId(), attempt.jobIid(), attempt.attempt());
        Files.createDirectories(path.getParent());
        return path;
    }

    private static long sizeOf(Path file) throws IOException {
        return Files.exists(file) ? Files.size(file) : 0L;
    }

    private static byte[] readBytes(Path file, long offset, int length) throws IOException {
        try (var raf = new RandomAccessFile(file.toFile(), "r")) {
            raf.seek(offset);
            var bytes = new byte[length];
            raf.readFully(bytes);
            return bytes;
        }
    }

    private static String checksumOf(long crc) {
        return String.format(Locale.ROOT, "crc32:%08x", crc);
    }

    /** Discards a rejected trace so the runner's full resend starts from an empty path. */
    public void reset(JobAttemptStub attempt) throws IOException {
        Files.deleteIfExists(traceFile(attempt));
    }

    /** Reads size and checksum in one pass so a concurrent patch cannot tear the two readings apart. */
    public StoredTrace stateOf(JobAttemptStub attempt) throws IOException {
        var file = traceFile(attempt);
        var crc = new CRC32();
        long size = 0;
        if (Files.exists(file)) {
            try (var in = Files.newInputStream(file)) {
                var buffer = new byte[8192];
                int read;
                while ((read = in.read(buffer)) != -1) {
                    crc.update(buffer, 0, read);
                    size += read;
                }
            }
        }
        return new StoredTrace(size, checksumOf(crc.getValue()));
    }

    public TracePatchResult patch(JobAttemptStub attempt, ContentRange range, byte[] chunk) throws IOException {
        heartbeat.job(attempt);

        var target = traceFile(attempt);
        var offsetLimit = props.maxBytes().toBytes();
        // The Runner sends an inclusive end (start + length - 1); a mismatch means the chunk is not what it claims.
        Errors.ILLEGAL_ARG.whenFalse(
                range.endInclusive() - range.start() + 1 == chunk.length,
                "Trace chunk length {0} does not match range {1}", chunk.length, range
        );

        var currentSize = sizeOf(target);
        if (range.start() > currentSize) {
            return new TracePatchResult.RangeMismatch(currentSize, range.start());
        }

        // A repeated PATCH usually replays bytes already stored; accept the identical prefix and append only the tail.
        var overlap = (int) Math.min(chunk.length, currentSize - range.start());
        if (overlap > 0) {
            var storedPrefix = readBytes(target, range.start(), overlap);
            if (!Arrays.equals(storedPrefix, 0, overlap, chunk, 0, overlap)) {
                return new TracePatchResult.RangeMismatch(currentSize, range.start());
            }
        }

        var tail = chunk.length - overlap;
        if (tail > 0) {
            RunnerErrors.RUNNER_TRACE_TOO_LARGE.whenFalse(
                    currentSize + tail <= offsetLimit,
                    "Trace offset exceeds limit {0}: stored={1} chunk={2}", offsetLimit, currentSize, tail
            );
            try (var raf = new RandomAccessFile(target.toFile(), "rw")) {
                var actualSize = raf.length();
                if (actualSize != currentSize) {
                    return new TracePatchResult.RangeMismatch(actualSize, range.start());
                }
                raf.seek(currentSize);
                raf.write(chunk, overlap, tail);
            }
        }

        log.trace("[Trace] Chunk accepted file={} range={} bytes={} appended={}", target, range, chunk.length, tail);
        return new TracePatchResult.Appended(currentSize + tail);
    }
}
