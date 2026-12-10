/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.systeminfo;

import org.junit.jupiter.api.Test;
import org.springframework.util.unit.DataSize;
import org.tabletest.junit.TableTest;

import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

class SystemInfoItemVOTest {

    @Test
    void ofPlainValueIsPresentAndNotSensitive() {
        var item = SystemInfoItemVO.of("k", "v", SystemInfoValueType.STRING, SystemInfoSource.COMPUTED);

        assertEquals("k", item.key());
        assertEquals("v", item.value());
        assertEquals(SystemInfoValueType.STRING, item.valueType());
        assertEquals(SystemInfoSource.COMPUTED, item.source());
        assertFalse(item.sensitive());
        assertTrue(item.present());
    }

    @Test
    void ofNullValueIsAbsent() {
        var item = SystemInfoItemVO.of("k", null, SystemInfoValueType.STRING, SystemInfoSource.ENV);

        assertNull(item.value());
        assertFalse(item.present());
        assertFalse(item.sensitive());
    }

    @Test
    void ofNumberRendersToString() {
        var item = SystemInfoItemVO.of("k", 42, SystemInfoValueType.NUMBER, SystemInfoSource.COMPUTED);

        assertEquals("42", item.value());
        assertTrue(item.present());
    }

    @Test
    void ofDurationRendersMillis() {
        var item = SystemInfoItemVO.of("k", Duration.ofSeconds(2), SystemInfoValueType.DURATION,
                SystemInfoSource.COMPUTED);

        assertEquals(String.valueOf(Duration.ofSeconds(2).toMillis()), item.value());
    }

    @Test
    void ofDataSizeRendersBytes() {
        var item = SystemInfoItemVO.of("k", DataSize.ofMegabytes(10), SystemInfoValueType.BYTES,
                SystemInfoSource.COMPUTED);

        assertEquals(String.valueOf(DataSize.ofMegabytes(10).toBytes()), item.value());
    }

    @Test
    void ofCollectionRendersOneEntryPerLine() {
        var item = SystemInfoItemVO.of("k", List.of("/a.jar", "/b.jar"), SystemInfoValueType.LIST,
                SystemInfoSource.CLASSPATH);

        assertEquals("/a.jar\n/b.jar", item.value());
        assertTrue(item.present());
    }

    @TableTest("""
            Scenario | key   | source
            computed | token | COMPUTED
            env      | pwd   | ENV
            """)
    void ofSecretHidesValue(String key, SystemInfoSource source) {
        var item = SystemInfoItemVO.ofSecret(key, source);

        assertThat(item.key()).as("key=%s source=%s", key, source).isEqualTo(key);
        assertThat(item.value()).as("key=%s source=%s", key, source).isNull();
        assertThat(item.valueType()).as("key=%s source=%s", key, source).isEqualTo(SystemInfoValueType.SECRET);
        assertThat(item.source()).as("key=%s source=%s", key, source).isEqualTo(source);
        assertThat(item.sensitive()).as("key=%s source=%s", key, source).isTrue();
        assertThat(item.present()).as("key=%s source=%s", key, source).isTrue();
    }
}
