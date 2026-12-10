/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.systeminfo;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import org.febit.libci.platform.common.domain.systeminfo.SystemInfoCategoryVO;
import org.febit.libci.platform.common.domain.systeminfo.SystemInfoItemVO;
import org.febit.libci.platform.common.domain.systeminfo.SystemInfoSensitivity;
import org.febit.libci.platform.common.domain.systeminfo.SystemInfoValueType;
import org.febit.libci.platform.common.systeminfo.SystemInfoSupport;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

class ClasspathInfoProviderTest {

    @Test
    void exposesClasspathAsInternalCategory() {
        var categories = new ClasspathInfoProvider().categories().toList();
        assertThat(categories).hasSize(1);
        SystemInfoCategoryVO cat = categories.get(0);
        assertEquals("classpath", cat.key());
        assertEquals("Classpath", cat.title());
        assertEquals(SystemInfoSensitivity.INTERNAL, cat.sensitivity());
        assertThat(cat.items()).isNotEmpty();
    }

    @Test
    void exposesClasspathEntriesAsOneList() {
        var items = new ClasspathInfoProvider().categories()
                .flatMap(c -> c.items().stream())
                .collect(Collectors.toMap(SystemInfoItemVO::key, i -> i));

        var entries = SystemInfoSupport.classpathEntries();
        assertThat(entries).isNotEmpty();
        assertEquals(SystemInfoValueType.LIST, items.get("classpath").valueType());
        assertEquals(String.join("\n", entries), items.get("classpath").value());
    }

    @Test
    void nonDirectoryEntriesDoNotCountAsDirs(@TempDir Path tempDir) throws IOException {
        var archive = Files.writeString(tempDir.resolve("extra.zip"), "payload").toString();
        var original = System.getProperty(SystemInfoSupport.JAVA_CLASS_PATH_PROP);
        var before = dirCount();
        try {
            System.setProperty(
                    SystemInfoSupport.JAVA_CLASS_PATH_PROP,
                    (original == null ? "" : original) + File.pathSeparator + archive
            );
            assertEquals(before, dirCount());
        } finally {
            if (original == null) {
                System.clearProperty(SystemInfoSupport.JAVA_CLASS_PATH_PROP);
            } else {
                System.setProperty(SystemInfoSupport.JAVA_CLASS_PATH_PROP, original);
            }
        }
    }

    private static long dirCount() {
        return new ClasspathInfoProvider().categories()
                .flatMap(c -> c.items().stream())
                .filter(item -> "dirCount".equals(item.key()))
                .mapToLong(item -> Long.parseLong(item.value()))
                .sum();
    }
}
