/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.systeminfo;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.domain.systeminfo.SystemInfoCategoryVO;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

class FrameworkInfoProviderTest {

    @Test
    void firstVersionSeparatorLocatesDashBeforeDigit() {
        assertEquals(10, FrameworkInfoProvider.firstVersionSeparator("jetcd-core-0.1.2"));
        assertEquals(11, FrameworkInfoProvider.firstVersionSeparator("spring-boot-3.2.0"));
        assertEquals(-1, FrameworkInfoProvider.firstVersionSeparator("noversion"));
    }

    @Test
    void exposesThreeFrameworkCategories() {
        var categories = new FrameworkInfoProvider().categories().toList();
        assertThat(categories).hasSize(3);
        assertThat(categories.stream().map(SystemInfoCategoryVO::key))
                .containsExactlyInAnyOrder("framework-core", "framework-deps", "framework-febit");
    }
}
