/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.systeminfo;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.domain.systeminfo.SystemInfoCategoryVO;
import org.febit.libci.platform.common.domain.systeminfo.SystemInfoItemVO;

import java.lang.management.ManagementFactory;
import java.util.List;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

class RuntimeInfoProviderTest {

    @Test
    void exposesThreeRuntimeCategories() {
        var categories = new RuntimeInfoProvider().categories().toList();
        assertThat(categories).hasSize(3);
        assertThat(categories.stream().map(SystemInfoCategoryVO::key))
                .containsExactlyInAnyOrder("runtime-jvm", "runtime-memory", "runtime-threads");
        assertThat(categories).allMatch(c -> c.items() != null);
    }

    @Test
    void filterJvmArgsStripsSensitiveKeysAndKeepsOneEntryPerArg() {
        var kept = RuntimeInfoProvider.filterJvmArgs(List.of(
                "-Dapp.name=demo",
                "-Ddb.password=secret",
                "-Xmx512m",
                "-Dapi_key=tk"));

        assertThat(kept).containsExactly("-Dapp.name=demo", "-Xmx512m");
    }

    @Test
    void pidParsesNumericPrefix() {
        assertNotNull(RuntimeInfoProvider.pid(ManagementFactory.getRuntimeMXBean()));
    }

    @Test
    void collectsCompletenessFields() {
        var items = new RuntimeInfoProvider().categories()
                .flatMap(c -> c.items().stream())
                .collect(Collectors.toMap(SystemInfoItemVO::key, i -> i));
        assertThat(items).containsKeys(
                "startTime", "uptime",
                "heapCommitted", "nonHeapMax", "metaspaceMax", "codeCacheMax",
                "directBufferUsed", "mappedBufferUsed",
                "daemonThreadCount", "deadlockedThreadCount");
    }
}
