/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.systeminfo;

import org.junit.jupiter.api.Test;
import org.springframework.util.unit.DataSize;

import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

class SystemInfoCategoryVOTest {

    private static Map<String, SystemInfoItemVO> itemsOf(SystemInfoCategoryVO category) {
        return category.items().stream()
                .collect(Collectors.toMap(SystemInfoItemVO::key, Function.identity()));
    }

    @Test
    void reflectsDeclaredItemTypes() {
        var items = itemsOf(SystemInfoCategoryVO.of(new SampleData()));

        assertThat(items).containsOnlyKeys(
                "text", "count", "total", "enabled", "home", "uptime", "initial", "missing",
                "classpath", "startedAt", "dueDate", "windowStartsAt", "uploadMax", "cp");

        assertEquals("hello", items.get("text").value());
        assertEquals(SystemInfoValueType.STRING, items.get("text").valueType());
        assertEquals(SystemInfoValueType.NUMBER, items.get("count").valueType());
        assertEquals(SystemInfoValueType.NUMBER, items.get("total").valueType());
        assertEquals(SystemInfoValueType.BOOLEAN, items.get("enabled").valueType());
        assertEquals(SystemInfoValueType.URL, items.get("home").valueType());
        assertEquals(SystemInfoValueType.DURATION, items.get("uptime").valueType());
        assertEquals(SystemInfoValueType.STRING, items.get("initial").valueType());

        assertEquals(SystemInfoValueType.LIST, items.get("classpath").valueType());
        assertEquals("/a.jar\n/b.jar", items.get("classpath").value());
        assertEquals(SystemInfoValueType.DATETIME, items.get("startedAt").valueType());
        assertEquals("2026-10-15T08:35:50Z", items.get("startedAt").value());

        assertEquals(SystemInfoValueType.DATETIME, items.get("dueDate").valueType());
        assertEquals("2026-10-15", items.get("dueDate").value());
        assertEquals(SystemInfoValueType.DATETIME, items.get("windowStartsAt").valueType());
        assertEquals("08:35:50", items.get("windowStartsAt").value());
        assertEquals(SystemInfoValueType.BYTES, items.get("uploadMax").valueType());
        assertEquals(String.valueOf(DataSize.ofMegabytes(10).toBytes()), items.get("uploadMax").value());

        assertEquals(SystemInfoValueType.MULTILINE, items.get("cp").valueType());
        assertEquals("a\nb", items.get("cp").value());
    }

    @Test
    void nullPropertyIsRenderedAsAbsent() {
        var items = itemsOf(SystemInfoCategoryVO.of(new SampleData()));

        assertNull(items.get("missing").value());
        assertFalse(items.get("missing").present());
        assertFalse(items.get("missing").sensitive());
    }

    @Test
    void categoryMetadataComesFromAnnotation() {
        var category = SystemInfoCategoryVO.of(new SampleData(),
                SystemInfoConnectivityVO.of(SystemInfoConnectivityStatus.OK, 12L));

        assertEquals("sample", category.key());
        assertEquals("Sample", category.title());
        assertEquals(SystemInfoSensitivity.RESTRICTED, category.sensitivity());
        assertThat(category.connectivity())
                .isEqualTo(SystemInfoConnectivityVO.of(SystemInfoConnectivityStatus.OK, 12L));
    }

    @Test
    void connectivityIsUnknownWithoutProbe() {
        assertNull(SystemInfoCategoryVO.of(new SampleData()).connectivity());
    }

    @Test
    void blankAnnotationFallsBackToClassName() {
        var category = SystemInfoCategoryVO.of(new BlankMetaData());

        assertEquals("BlankMetaData", category.key());
        assertEquals("BlankMetaData", category.title());
        assertEquals(SystemInfoSensitivity.PUBLIC, category.sensitivity());
    }

    @Test
    void unannotatedDataDefaultsToInternalSensitivity() {
        var category = SystemInfoCategoryVO.of(new UnannotatedData());

        assertEquals("UnannotatedData", category.key());
        assertEquals("UnannotatedData", category.title());
        assertEquals(SystemInfoSensitivity.INTERNAL, category.sensitivity());
    }

    @Test
    void ofUnavailableKeepsMetadataButNoItems() {
        var category = SystemInfoCategoryVO.ofUnavailable(SampleData.class);

        assertEquals("sample", category.key());
        assertEquals("Sample", category.title());
        assertEquals(SystemInfoSensitivity.RESTRICTED, category.sensitivity());
        assertThat(category.items()).isEmpty();
        assertNull(category.connectivity());
    }

    @Test
    void ofInternalMarksInternalSensitivity() {
        var category = SystemInfoCategoryVO.ofInternal("k", "T", List.of());

        assertEquals("k", category.key());
        assertEquals("T", category.title());
        assertEquals(SystemInfoSensitivity.INTERNAL, category.sensitivity());
        assertNull(category.connectivity());
        assertThat(category.items()).isEmpty();
    }

    @SystemInfoCategory(key = "sample", title = "Sample", sensitivity = SystemInfoSensitivity.RESTRICTED)
    public static class SampleData implements SystemInfoData {

        public String getText() {
            return "hello";
        }

        public int getCount() {
            return 3;
        }

        public Long getTotal() {
            return 4L;
        }

        public boolean isEnabled() {
            return true;
        }

        public URI getHome() {
            return URI.create("https://example");
        }

        public Duration getUptime() {
            return Duration.ofMillis(1500);
        }

        public Character getInitial() {
            return 'A';
        }

        public String getMissing() {
            return null;
        }

        public List<String> getClasspath() {
            return List.of("/a.jar", "/b.jar");
        }

        public Instant getStartedAt() {
            return Instant.parse("2026-10-15T08:35:50Z");
        }

        public LocalDate getDueDate() {
            return LocalDate.of(2026, 10, 15);
        }

        public LocalTime getWindowStartsAt() {
            return LocalTime.of(8, 35, 50);
        }

        public DataSize getUploadMax() {
            return DataSize.ofMegabytes(10);
        }

        @SystemInfo(key = "cp", type = SystemInfoValueType.MULTILINE)
        public String getJvmArgs() {
            return "a\nb";
        }
    }

    public static class UnannotatedData implements SystemInfoData {

        public String getText() {
            return "hello";
        }
    }

    @SystemInfoCategory(sensitivity = SystemInfoSensitivity.PUBLIC)
    public static class BlankMetaData implements SystemInfoData {

        public String getText() {
            return "hello";
        }
    }
}
