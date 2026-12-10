/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.systeminfo;

import org.junit.jupiter.api.Test;
import org.tabletest.junit.TableTest;

import org.febit.libci.platform.common.domain.systeminfo.SystemInfo;
import org.febit.libci.platform.common.domain.systeminfo.SystemInfoCategory;
import org.febit.libci.platform.common.domain.systeminfo.SystemInfoCategoryVO;
import org.febit.libci.platform.common.domain.systeminfo.SystemInfoConnectivityStatus;
import org.febit.libci.platform.common.domain.systeminfo.SystemInfoData;
import org.febit.libci.platform.common.domain.systeminfo.SystemInfoItemVO;
import org.febit.libci.platform.common.domain.systeminfo.SystemInfoSource;
import org.febit.libci.platform.common.domain.systeminfo.SystemInfoValueType;

import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

class SystemInfoSupportTest {

    @TableTest("""
            Scenario        | key             | expectSensitive
            db_password     | db_password     | true
            apiKey          | apiKey          | true
            ACCESS_KEY      | ACCESS_KEY      | true
            private_Key     | private_Key     | true
            git_credential  | git_credential  | true
            truststore_pass | truststore_pass | true
            username        | username        | false
            region          | region          | false
            db_url          | db_url          | false
            null key        |                 | false
            """)
    void isSensitiveKey(String key, boolean expectSensitive) {
        assertThat(SystemInfoSupport.isSensitiveKey(key)).as("key=%s", key).isEqualTo(expectSensitive);
    }

    @TableTest("""
            Scenario                 | url                                  | expectMasked
            strips postgres userinfo | postgres://user:secret@host:5432/db  | postgres://***:***@host:5432/db
            strips amqp userinfo     | amqp://guest:guest@broker:5672/vhost | amqp://***:***@broker:5672/vhost
            strips user-only info    | https://admin@host:8080/path         | https://***@host:8080/path
            keeps at-sign in path    | https://host:8080/a@b                | https://host:8080/a@b
            passthrough no userinfo  | https://host:8080/path               | https://host:8080/path
            passthrough host only    | postgres://host:5432/db              | postgres://host:5432/db
            null url                 |                                      |
            """)
    void maskUrl(String url, String expectMasked) {
        assertThat(SystemInfoSupport.maskUrl(url)).as("url=%s", url).isEqualTo(expectMasked);
    }

    @Test
    void parseIntParsesAndToleratesInvalid() {
        assertEquals(42, SystemInfoSupport.parseInt(" 42 "));
        assertEquals(-7, SystemInfoSupport.parseInt("-7"));
        assertNull(SystemInfoSupport.parseInt(null));
        assertNull(SystemInfoSupport.parseInt("  "));
        assertNull(SystemInfoSupport.parseInt("abc"));
    }

    @Test
    void parseLongParsesAndToleratesInvalid() {
        assertEquals(123L, SystemInfoSupport.parseLong(" 123 "));
        assertNull(SystemInfoSupport.parseLong(null));
        assertNull(SystemInfoSupport.parseLong("  "));
        assertNull(SystemInfoSupport.parseLong("xyz"));
    }

    @Test
    void probeGradesReachability() {
        assertEquals(SystemInfoConnectivityStatus.OK, SystemInfoSupport.probe("ok", () -> true).status());
        assertEquals(SystemInfoConnectivityStatus.UNREACHABLE, SystemInfoSupport.probe("unreachable", () -> false).status());
        assertEquals(SystemInfoConnectivityStatus.UNREACHABLE, SystemInfoSupport.probe("throws", () -> {
            throw new IllegalStateException("boom");
        }).status());
    }

    @Test
    void probeMarksDegradedWhenSlow() throws InterruptedException {
        var connectivity = SystemInfoSupport.probe("slow", () -> {
            Thread.sleep(1100);
            return true;
        });

        assertEquals(SystemInfoConnectivityStatus.DEGRADED, connectivity.status());
        assertThat(connectivity.latencyMs()).isNotNull().isGreaterThanOrEqualTo(1000L);
    }

    @Test
    void probeRestoresInterruptFlag() {
        var connectivity = SystemInfoSupport.probe("interrupted", () -> {
            throw new InterruptedException();
        });
        assertEquals(SystemInfoConnectivityStatus.UNREACHABLE, connectivity.status());
        assertTrue(Thread.currentThread().isInterrupted());
        Thread.interrupted();
    }

    @Test
    void ofReflectsAnnotatedRecordItems() {
        var items = SystemInfoCategoryVO.of(new Sample(1024L, "renamed-value", "plain-value")).items();
        assertThat(items).hasSize(3);
        var byKey = items.stream().collect(Collectors.toMap(SystemInfoItemVO::key, i -> i));
        assertThat(byKey).containsKeys("size", "renamed", "plain");
        assertEquals(SystemInfoValueType.BYTES, byKey.get("size").valueType());
        assertEquals("renamed-value", byKey.get("renamed").value());
        assertEquals("plain-value", byKey.get("plain").value());
    }

    @Test
    void toItemsFromEntriesMasksSensitiveAndSorts() {
        var items = SystemInfoSupport.toItems(
                Stream.of(
                        Map.entry("db_password", "secret"),
                        Map.entry("region", "us"),
                        Map.entry("apiKey", "k")),
                SystemInfoSource.ENV).toList();
        assertThat(items).extracting(SystemInfoItemVO::key).containsExactly("apiKey", "db_password", "region");
        var pw = items.stream().filter(i -> "db_password".equals(i.key())).findFirst().orElseThrow();
        assertTrue(pw.sensitive());
        assertNull(pw.value());
        var region = items.stream().filter(i -> "region".equals(i.key())).findFirst().orElseThrow();
        assertFalse(region.sensitive());
        assertEquals("us", region.value());
    }

    @Test
    void toItemsStripsUrlUserinfoInValues() {
        var items = SystemInfoSupport.toItems(
                Stream.of(
                        Map.entry("datasource_url", "postgresql://user:secret@db:5432/app"),
                        Map.entry("region", "us")),
                SystemInfoSource.SYSTEM_PROPERTY).toList();
        assertEquals("datasource_url", items.get(0).key());
        assertFalse(items.get(0).sensitive());
        assertEquals("postgresql://***:***@db:5432/app", items.get(0).value());
        assertEquals("us", items.get(1).value());
    }

    @Test
    void classpathEntriesNotEmpty() {
        assertThat(SystemInfoSupport.classpathEntries()).isNotEmpty();
    }

    @SystemInfoCategory(key = "sample", title = "Sample")
    record Sample(
            @SystemInfo(type = SystemInfoValueType.BYTES) Long size,
            @SystemInfo(key = "renamed") String name,
            String plain) implements SystemInfoData {
    }
}
