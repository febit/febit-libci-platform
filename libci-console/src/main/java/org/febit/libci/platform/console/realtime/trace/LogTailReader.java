/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.realtime.trace;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;

import lombok.experimental.UtilityClass;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

@Slf4j
@UtilityClass
public class LogTailReader {

    private static final int LINE_COUNT_CACHE_MAX = 8192;

    private static final Cache<Path, long[]> LINE_COUNT_CACHE = Caffeine.newBuilder()
            .maximumSize(LINE_COUNT_CACHE_MAX)
            .build();

    private static final int BUF_SIZE = 8192;

    /**
     * {@code targetLine} at or past EOF yields no line, with the byte offset left at EOF.
     */
    public static ReadResult readFromLine(Path file, long targetLine, int maxLines, boolean tailComplete) {
        long total = countLines(file);
        long fromLine = Math.max(targetLine, 0);
        var lines = new ArrayList<TraceLine>();
        try (var raf = new RandomAccessFile(file.toFile(), "r")) {
            raf.seek(findTailStart(raf, total - fromLine));
            while (true) {
                var result = readSegment(raf);
                if (result == null) {
                    return new ReadResult(lines, raf.getFilePointer(), fromLine, total, false, false, true);
                }
                if (lines.size() >= maxLines) {
                    return new ReadResult(lines, result.startOffset, fromLine, total, true, false, true);
                }
                lines.add(result.line);
                if (!isTerminated(result.line)) {
                    var offset = tailComplete ? result.nextOffset : result.startOffset;
                    return new ReadResult(lines, offset, fromLine, total, false, false, tailComplete);
                }
            }
        } catch (IOException e) {
            logReadFailure(file, e);
            return ReadResult.readFailure(0);
        }
    }

    public static ReadResult readTail(Path file, long total, long byteOffset, int maxLines, boolean tailComplete) {
        var lines = new ArrayList<TraceLine>();
        try (var raf = new RandomAccessFile(file.toFile(), "r")) {
            raf.seek(byteOffset);
            while (true) {
                var result = readSegment(raf);
                if (result == null) {
                    return new ReadResult(lines, raf.getFilePointer(), 0, total, false, false, true);
                }
                if (lines.size() >= maxLines) {
                    return new ReadResult(lines, result.startOffset, 0, total, true, false, true);
                }
                lines.add(result.line);
                if (!isTerminated(result.line)) {
                    var offset = tailComplete ? result.nextOffset : result.startOffset;
                    return new ReadResult(lines, offset, 0, total, false, false, tailComplete);
                }
            }
        } catch (IOException e) {
            logReadFailure(file, e);
            return ReadResult.readFailure(0);
        }
    }

    public static ReadResult readBackward(Path file, long total, long endLine, int maxLines) {
        if (endLine <= 0 || maxLines <= 0 || total <= 0) {
            return new ReadResult(List.of(), 0, 0, total, false, false, true);
        }
        long startLine = Math.max(0, endLine - maxLines);
        if (startLine >= total) {
            return new ReadResult(List.of(), 0, startLine, total, false, startLine > 0, true);
        }
        var lines = new ArrayList<TraceLine>();
        try (var raf = new RandomAccessFile(file.toFile(), "r")) {
            long byteStart = findTailStart(raf, total - startLine);
            raf.seek(byteStart);
            long lineIndex = startLine;
            while (lineIndex < endLine) {
                var result = readSegment(raf);
                if (result == null) {
                    break;
                }
                lines.add(result.line);
                lineIndex++;
            }
            return new ReadResult(lines, 0, startLine, total, false, startLine > 0, true);
        } catch (IOException e) {
            logReadFailure(file, e);
            return ReadResult.readFailure(0);
        }
    }

    public static ReadResult readForward(Path file, long total, long startLine, int maxLines) {
        if (maxLines <= 0 || total <= 0) {
            return new ReadResult(List.of(), 0, Math.max(startLine, 0), total, false, false, true);
        }
        if (startLine < 0) {
            startLine = 0;
        }
        var lines = new ArrayList<TraceLine>();
        try (var raf = new RandomAccessFile(file.toFile(), "r")) {
            long byteStart = findTailStart(raf, total - startLine);
            raf.seek(byteStart);
            long lineIndex = startLine;
            boolean hasMore = false;
            while (lineIndex < total) {
                var result = readSegment(raf);
                if (result == null) {
                    break;
                }
                lines.add(result.line);
                lineIndex++;
                if (lines.size() >= maxLines) {
                    hasMore = readSegment(raf) != null;
                    break;
                }
            }
            return new ReadResult(lines, 0, startLine, total, false, hasMore, true);
        } catch (IOException e) {
            logReadFailure(file, e);
            return ReadResult.readFailure(0);
        }
    }

    /**
     * Byte offset {@code linesFromEnd} lines before EOF; {@code 0} for an empty file, EOF when the count is not
     * positive.
     */
    private static long findTailStart(RandomAccessFile raf, long linesFromEnd) throws IOException {
        long size = raf.length();
        if (size == 0) {
            return 0;
        }
        if (linesFromEnd <= 0) {
            return size;
        }
        raf.seek(size - 1);
        boolean endsWithNewline = (raf.read() == '\n');
        long needed = endsWithNewline ? linesFromEnd + 1 : linesFromEnd;
        long nl = 0;
        long pos = size;
        byte[] buf = new byte[BUF_SIZE];
        while (pos > 0 && nl < needed) {
            int len = (int) Math.min(buf.length, pos);
            long blockStart = pos - len;
            raf.seek(blockStart);
            int read = raf.read(buf, 0, len);
            if (read <= 0) {
                break;
            }
            for (int i = read - 1; i >= 0; i--) {
                if (buf[i] == '\n') {
                    nl++;
                    if (nl == needed) {
                        return blockStart + i + 1;
                    }
                }
            }
            pos = blockStart;
        }
        return 0;
    }

    public static long countLines(Path file) {
        var cached = LINE_COUNT_CACHE.getIfPresent(file);
        try (var raf = new RandomAccessFile(file.toFile(), "r")) {
            long size = raf.length();
            if (cached != null) {
                if (cached[0] == size) {
                    return totalOf(cached);
                }
                if (cached[0] > size) {
                    var full = scanAll(raf);
                    LINE_COUNT_CACHE.put(file, full);
                    return totalOf(full);
                }
                long nl = cached[1] + countNewlines(raf, cached[0], size);
                raf.seek(size - 1);
                boolean endsWithNewline = raf.read() == '\n';
                var entry = new long[]{size, nl, endsWithNewline ? 1 : 0};
                LINE_COUNT_CACHE.put(file, entry);
                return totalOf(entry);
            }
            var full = scanAll(raf);
            LINE_COUNT_CACHE.put(file, full);
            return totalOf(full);
        } catch (IOException e) {
            logReadFailure(file, e);
            return cached != null ? totalOf(cached) : 0;
        }
    }

    private static long totalOf(long[] entry) {
        return entry[1] + (entry[2] == 1 ? 0 : 1);
    }

    private static long[] scanAll(RandomAccessFile raf) throws IOException {
        long size = raf.length();
        if (size == 0) {
            return new long[]{0, 0, 0};
        }
        long nl = 0;
        byte[] buf = new byte[BUF_SIZE];
        long pos = 0;
        while (pos < size) {
            int len = (int) Math.min(buf.length, size - pos);
            raf.seek(pos);
            int read = raf.read(buf, 0, len);
            if (read <= 0) {
                break;
            }
            for (int i = 0; i < read; i++) {
                if (buf[i] == '\n') {
                    nl++;
                }
            }
            pos += read;
        }
        raf.seek(size - 1);
        boolean endsWithNewline = raf.read() == '\n';
        return new long[]{size, nl, endsWithNewline ? 1 : 0};
    }

    private static long countNewlines(RandomAccessFile raf, long from, long to) throws IOException {
        long nl = 0;
        byte[] buf = new byte[BUF_SIZE];
        long pos = from;
        while (pos < to) {
            int len = (int) Math.min(buf.length, to - pos);
            raf.seek(pos);
            int read = raf.read(buf, 0, len);
            if (read <= 0) {
                break;
            }
            for (int i = 0; i < read; i++) {
                if (buf[i] == '\n') {
                    nl++;
                }
            }
            pos += read;
        }
        return nl;
    }

    private static @Nullable Segment readSegment(RandomAccessFile raf) throws IOException {
        byte[] buf = new byte[BUF_SIZE];
        long bufBase = raf.getFilePointer();
        int bufEnd = 0;
        int bufPos = 0;
        var raw = new ByteArrayOutputStream(BUF_SIZE);
        while (true) {
            int c;
            if (bufPos < bufEnd) {
                c = buf[bufPos++] & 0xFF;
            } else {
                bufBase = raf.getFilePointer();
                bufEnd = raf.read(buf);
                bufPos = 0;
                if (bufEnd <= 0) {
                    c = -1;
                } else {
                    c = buf[bufPos++] & 0xFF;
                }
            }
            if (c == -1) {
                if (raw.size() == 0) {
                    return null;
                }
                return segment(raw, raf, bufBase + bufPos);
            }
            raw.write(c);
            if (c == '\n') {
                return segment(raw, raf, bufBase + bufPos);
            }
        }
    }

    private static Segment segment(ByteArrayOutputStream raw, RandomAccessFile raf, long offset)
            throws IOException {
        int length = raw.size();
        var text = new String(raw.toByteArray(), StandardCharsets.UTF_8);
        raw.reset();
        raf.seek(offset);
        return new Segment(new TraceLine(text), offset - length, offset);
    }

    private static boolean isTerminated(TraceLine line) {
        return line.text().endsWith("\n");
    }

    private static void logReadFailure(Path file, IOException e) {
        // A trace file that has not been created yet (or was already cleaned up) is a normal state.
        if (e instanceof NoSuchFileException) {
            log.debug("[Trace] Trace file is gone before reading: {}", file);
            return;
        }
        log.warn("[Trace] Failed to read trace file {}", file, e);
    }

    public record ReadResult(
            List<TraceLine> lines,
            long nextByteOffset,
            long lineOffset,
            long totalLines,
            boolean truncated,
            boolean hasMore,
            boolean lastLineComplete,
            boolean readFailed
    ) {
        public ReadResult(
                List<TraceLine> lines,
                long nextByteOffset,
                long lineOffset,
                long totalLines,
                boolean truncated,
                boolean hasMore,
                boolean lastLineComplete
        ) {
            this(lines, nextByteOffset, lineOffset, totalLines, truncated, hasMore, lastLineComplete, false);
        }

        public static ReadResult empty() {
            return new ReadResult(List.of(), 0, 0, 0, false, false, true);
        }

        public static ReadResult readFailure(long byteOffset) {
            return new ReadResult(List.of(), byteOffset, 0, 0, false, false, true, true);
        }
    }

    private record Segment(TraceLine line, long startOffset, long nextOffset) {
    }
}
