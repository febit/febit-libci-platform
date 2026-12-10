/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.util;

import org.febit.libci.core.dotenv.DotenvParser;
import org.febit.libci.platform.common.domain.artifact.DotenvReport;

import lombok.experimental.UtilityClass;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

@Slf4j
@UtilityClass
public class DotenvExtractor {

    private static final int MAX_REPORT_BYTES = 1024 * 1024;

    public static List<DotenvReport> extract(List<String> paths, Path zipPath) throws IOException {
        var reports = new ArrayList<DotenvReport>(paths.size());
        try (var zip = new ZipFile(zipPath.toFile())) {
            for (var path : paths) {
                var entry = findZipEntry(zip, path);
                if (entry == null) {
                    log.info("[System] Dotenv report declared in spec not found in artifact zip: {}", path);
                    continue;
                }
                try (var in = zip.getInputStream(entry)) {
                    var bytes = in.readNBytes(MAX_REPORT_BYTES + 1);
                    if (bytes.length > MAX_REPORT_BYTES) {
                        log.warn("[System] Dotenv report exceeds {} bytes, skipped: {}", MAX_REPORT_BYTES, path);
                        continue;
                    }
                    var entries = DotenvParser.parse(new String(bytes, StandardCharsets.UTF_8));
                    reports.add(new DotenvReport(path, entries));
                }
            }
        }
        return reports;
    }

    @Nullable
    private static ZipEntry findZipEntry(ZipFile zip, String reportPath) {
        var normalized = reportPath.startsWith("/") ? reportPath.substring(1) : reportPath;
        for (var e = zip.entries(); e.hasMoreElements(); ) {
            var entry = e.nextElement();
            if (entry.isDirectory()) {
                continue;
            }
            var name = entry.getName();
            if (name.equals(normalized) || name.endsWith("/" + normalized)) {
                return entry;
            }
        }
        return null;
    }
}
