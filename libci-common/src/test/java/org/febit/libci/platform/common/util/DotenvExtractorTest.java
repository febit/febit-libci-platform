/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.util;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;

class DotenvExtractorTest {

    @TempDir
    Path tempDir;

    private Path zipWith(List<String> names, String content) throws Exception {
        var zip = tempDir.resolve("artifact.zip");
        try (var out = new ZipOutputStream(Files.newOutputStream(zip))) {
            for (var name : names) {
                out.putNextEntry(new ZipEntry(name));
                out.write(content.getBytes(StandardCharsets.UTF_8));
                out.closeEntry();
            }
        }
        return zip;
    }

    @Test
    void extractsExistingReport() throws Exception {
        var zip = zipWith(List.of("dotenv/.env", "other.txt"), "FOO=bar\nBAZ=qux\n");
        var reports = DotenvExtractor.extract(List.of("dotenv/.env"), zip);
        assertThat(reports).hasSize(1);
        assertEquals("dotenv/.env", reports.getFirst().path());
        assertThat(reports.getFirst().entries()).isNotEmpty();
    }

    @Test
    void leadingSlashNormalized() throws Exception {
        var zip = zipWith(List.of("dotenv/.env"), "A=1\n");
        var reports = DotenvExtractor.extract(List.of("/dotenv/.env"), zip);
        assertThat(reports).hasSize(1);
        assertThat(reports.getFirst().entries()).isNotEmpty();
    }

    @Test
    void missingReportSkipped() throws Exception {
        var zip = zipWith(List.of("present.env"), "A=1\n");
        var reports = DotenvExtractor.extract(List.of("present.env", "absent.env"), zip);
        assertThat(reports).hasSize(1);
        assertEquals("present.env", reports.getFirst().path());
    }

    @Test
    void trailingSegmentMatch() throws Exception {
        var zip = zipWith(List.of("nested/deep/.env"), "X=Y\n");
        var reports = DotenvExtractor.extract(List.of("deep/.env"), zip);
        assertThat(reports).hasSize(1);
    }

    @Test
    void emptyPathListYieldsEmpty() throws Exception {
        var zip = zipWith(List.of("a.env"), "A=1\n");
        assertThat(DotenvExtractor.extract(List.of(), zip)).isEmpty();
    }

    @Test
    void skipsOversizedReport() throws Exception {
        var zip = zipWith(List.of("big.env"), "A=".repeat(600 * 1024));
        assertThat(DotenvExtractor.extract(List.of("big.env"), zip)).isEmpty();
    }
}
