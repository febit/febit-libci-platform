/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.systeminfo;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.domain.systeminfo.SystemInfoItemVO;

import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

class OsInfoProviderTest {

    @Test
    void exposesTheDeploymentEnvironmentOnly() {
        var categories = new OsInfoProvider().categories().toList();

        assertThat(categories).hasSize(1);
        assertThat(categories.getFirst().key()).isEqualTo("os-system");
        assertThat(categories).allMatch(c -> c.items() != null);
    }

    @Test
    void doesNotCollectResourceMetrics() {
        var items = new OsInfoProvider().categories()
                .flatMap(c -> c.items().stream())
                .collect(Collectors.toMap(SystemInfoItemVO::key, i -> i));

        assertThat(items).containsKeys("fileEncoding", "userTimezone", "userCountry");
        assertThat(items).doesNotContainKeys(
                "systemCpuLoadPercent", "physicalMemoryUsed", "swapTotal", "swapFree",
                "diskUsed", "diskUsagePercent"
        );
    }
}
