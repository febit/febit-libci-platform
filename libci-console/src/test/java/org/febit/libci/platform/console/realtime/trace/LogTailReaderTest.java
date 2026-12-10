/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.realtime.trace;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

class LogTailReaderTest {

    private static final String FIVE_LINES = "a\nb\nc\nd\ne\n";

    @TempDir
    Path tempDir;

    private static List<String> texts(LogTailReader.ReadResult result) {
        return result.lines().stream().map(TraceLine::text).toList();
    }

    private Path writeLog(String content) throws IOException {
        var file = tempDir.resolve("1-1.log");
        Files.writeString(file, content, StandardCharsets.UTF_8);
        return file;
    }

    @Test
    void readFromLineReadsFromIndex() throws IOException {
        var file = writeLog(FIVE_LINES);

        var result = LogTailReader.readFromLine(file, 2, 100, true);

        assertThat(texts(result)).containsExactly("c\n", "d\n", "e\n");
        assertEquals(2, result.lineOffset());
        assertEquals(5, result.totalLines());
        assertFalse(result.truncated());
    }

    @Test
    void readFromLineAtEndOfFileYieldsNothingAndParksAtEof() throws IOException {
        var file = writeLog(FIVE_LINES);

        var result = LogTailReader.readFromLine(file, 5, 100, true);

        assertThat(texts(result)).isEmpty();
        assertEquals(5, result.totalLines());
        assertEquals(Files.size(file), result.nextByteOffset());
    }

    @Test
    void readFromLinePastEndOfFileYieldsNothing() throws IOException {
        var file = writeLog(FIVE_LINES);

        assertThat(texts(LogTailReader.readFromLine(file, 99, 100, true))).isEmpty();
    }

    @Test
    void aTraceFileThatDoesNotExistYetReadsAsEmpty() {
        var file = tempDir.resolve("1-1.log");

        assertThat(texts(LogTailReader.readFromLine(file, 0, 10, true))).isEmpty();
        assertThat(texts(LogTailReader.readTail(file, 0, 0, 10, true))).isEmpty();
        assertThat(texts(LogTailReader.readBackward(file, 0, 0, 10))).isEmpty();
        assertThat(texts(LogTailReader.readForward(file, 0, 0, 10))).isEmpty();
        assertEquals(0, LogTailReader.countLines(file));
    }

    @Test
    void readFromLineClampsNegativeIndexToStart() throws IOException {
        var file = writeLog(FIVE_LINES);

        assertThat(texts(LogTailReader.readFromLine(file, -3, 2, true))).containsExactly("a\n", "b\n");
    }

    @Test
    void readFromLineStopsAtLimitAndReportsTruncation() throws IOException {
        var file = writeLog(FIVE_LINES);

        var result = LogTailReader.readFromLine(file, 0, 2, true);

        assertThat(texts(result)).containsExactly("a\n", "b\n");
        assertTrue(result.truncated());
    }

    @Test
    void readForwardStartsAtCursorIndex() throws IOException {
        var file = writeLog(FIVE_LINES);

        var result = LogTailReader.readForward(file, 5, 2, 10);

        assertThat(texts(result)).containsExactly("c\n", "d\n", "e\n");
        assertEquals(2, result.lineOffset());
    }

    @Test
    void readBackwardEndsBeforeCursorIndex() throws IOException {
        var file = writeLog(FIVE_LINES);

        var result = LogTailReader.readBackward(file, 5, 4, 10);

        assertThat(texts(result)).containsExactly("a\n", "b\n", "c\n", "d\n");
        assertThat(result.lineOffset()).isZero();
        assertFalse(result.hasMore());
    }

    @Test
    void readTailResumesFromReturnedByteOffset() throws IOException {
        var file = writeLog(FIVE_LINES);

        var first = LogTailReader.readTail(file, 5, 0, 2, true);
        assertThat(texts(first)).containsExactly("a\n", "b\n");
        assertTrue(first.truncated());

        var rest = LogTailReader.readTail(file, 5, first.nextByteOffset(), 10, true);
        assertThat(texts(rest)).containsExactly("c\n", "d\n", "e\n");
    }

    @Test
    void readTailReparsesUnterminatedTrailingLine() throws IOException {
        var file = writeLog("a\nb");

        var partial = LogTailReader.readTail(file, 2, 0, 10, false);

        assertThat(texts(partial)).containsExactly("a\n", "b");
        assertFalse(partial.lastLineComplete());
        assertEquals(2, partial.nextByteOffset());

        Files.writeString(file, "\nc\n", StandardCharsets.UTF_8, StandardOpenOption.APPEND);
        var resumed = LogTailReader.readTail(file, 3, partial.nextByteOffset(), 10, false);

        assertThat(texts(resumed)).containsExactly("b\n", "c\n");
        assertTrue(resumed.lastLineComplete());
    }

    @Test
    void readTailAcceptsUnterminatedTailWhenComplete() throws IOException {
        var file = writeLog("a\nb");

        var result = LogTailReader.readTail(file, 2, 0, 10, true);

        assertThat(texts(result)).containsExactly("a\n", "b");
        assertTrue(result.lastLineComplete());
        assertEquals(3, result.nextByteOffset());
    }

    @Test
    void countLinesCountsUnterminatedTrailingLineAndFollowsGrowth() throws IOException {
        var file = writeLog("a\nb\nc\n");
        assertEquals(3, LogTailReader.countLines(file));

        Files.writeString(file, "d", StandardCharsets.UTF_8, StandardOpenOption.APPEND);
        assertEquals(4, LogTailReader.countLines(file));

        Files.writeString(file, "\ne\n", StandardCharsets.UTF_8, StandardOpenOption.APPEND);
        assertEquals(5, LogTailReader.countLines(file));
    }

    @Test
    void sectionMarkerLineStaysOneRecord() throws IOException {
        var file = writeLog(
                "2026-11-01T11:46:28.522029Z 00O section_start:1793533588:prepare_executor\r\u001B[0K\n"
                        + "2026-11-01T11:46:29.000000Z 00O \u001B[0KRunning with gitlab-runner\n"
        );

        var result = LogTailReader.readTail(file, LogTailReader.countLines(file), 0, 10, true);

        assertThat(texts(result)).containsExactly(
                "2026-11-01T11:46:28.522029Z 00O section_start:1793533588:prepare_executor\r\u001B[0K\n",
                "2026-11-01T11:46:29.000000Z 00O \u001B[0KRunning with gitlab-runner\n"
        );
        assertEquals(2, result.totalLines());
    }

    @Test
    void lineIndexesStayAlignedWithCrBearingFile() throws IOException {
        var file = writeLog("a\r\u001B[0K\nb\nc\n");
        long total = LogTailReader.countLines(file);
        assertEquals(3, total);

        var forward = LogTailReader.readForward(file, total, 1, 1);
        assertThat(texts(forward)).containsExactly("b\n");
        assertEquals(1, forward.lineOffset());
        assertTrue(forward.hasMore());

        var backward = LogTailReader.readBackward(file, total, 2, 1);
        assertThat(texts(backward)).containsExactly("b\n");
        assertEquals(1, backward.lineOffset());
    }

    @Test
    void readFromLineResumesAfterCrBearingLine() throws IOException {
        var file = writeLog("a\r\u001B[0K\nb\nc\n");

        var result = LogTailReader.readFromLine(file, 2, 10, true);

        assertThat(texts(result)).containsExactly("c\n");
        assertEquals(2, result.lineOffset());
        assertEquals(3, result.totalLines());
    }

    @Test
    void readTailResumesAcrossCrBearingLines() throws IOException {
        var file = writeLog("a\r\u001B[0K\nb\nc\n");

        var first = LogTailReader.readTail(file, LogTailReader.countLines(file), 0, 1, false);

        assertThat(texts(first)).containsExactly("a\r\u001B[0K\n");
        assertTrue(first.truncated());

        var rest = LogTailReader.readTail(file, LogTailReader.countLines(file), first.nextByteOffset(), 10, true);

        assertThat(texts(rest)).containsExactly("b\n", "c\n");
    }

    @Test
    void countLinesFollowsCrBearingGrowth() throws IOException {
        var file = writeLog("a\r\u001B[0K\n");
        assertEquals(1, LogTailReader.countLines(file));

        Files.writeString(file, "b\r\u001B[0K\n", StandardCharsets.UTF_8, StandardOpenOption.APPEND);
        assertEquals(2, LogTailReader.countLines(file));
    }

    @Test
    void countLinesRescansWhenFileShrinks() throws IOException {
        var file = writeLog("a\r\u001B[0K\nb\n");
        assertEquals(2, LogTailReader.countLines(file));

        Files.writeString(file, "x\n", StandardCharsets.UTF_8);
        assertEquals(1, LogTailReader.countLines(file));
    }

    @Test
    void crlfKeepsCarriageReturnInLineText() throws IOException {
        var file = writeLog("a\r\nb\r\n");

        var result = LogTailReader.readTail(file, LogTailReader.countLines(file), 0, 10, true);

        assertThat(texts(result)).containsExactly("a\r\n", "b\r\n");
        assertEquals(2, result.totalLines());
    }

    @Test
    void trailingCarriageReturnWithoutLineFeedIsStillIncomplete() throws IOException {
        var file = writeLog("a\r");

        var partial = LogTailReader.readTail(file, LogTailReader.countLines(file), 0, 10, false);

        assertThat(texts(partial)).containsExactly("a\r");
        assertFalse(partial.lastLineComplete());
        assertEquals(0, partial.nextByteOffset());

        Files.writeString(file, "\nb\n", StandardCharsets.UTF_8, StandardOpenOption.APPEND);
        var resumed = LogTailReader.readTail(file, LogTailReader.countLines(file), 0, 10, true);

        assertThat(texts(resumed)).containsExactly("a\r\n", "b\n");
        assertEquals(2, resumed.totalLines());
    }

    @Test
    void readFailuresAreFlaggedInsteadOfLookingLikeAnEmptyFile(@TempDir Path tempDir) throws IOException {
        var notAFile = Files.createDirectory(tempDir.resolve("not-a-file"));

        assertTrue(LogTailReader.readTail(notAFile, 5, 42, 10, true).readFailed());
        assertTrue(LogTailReader.readFromLine(notAFile, 0, 10, true).readFailed());
        assertTrue(LogTailReader.readForward(notAFile, 5, 0, 10).readFailed());
        assertTrue(LogTailReader.readBackward(notAFile, 5, 5, 10).readFailed());
    }

    @Test
    void normalReadsAreNotFlaggedAsFailures() throws IOException {
        var file = writeLog(FIVE_LINES);

        assertFalse(LogTailReader.readTail(file, 5, 0, 10, true).readFailed());
        assertFalse(LogTailReader.ReadResult.empty().readFailed());
    }
}
