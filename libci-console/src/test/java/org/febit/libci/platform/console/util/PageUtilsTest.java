/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.util;

import org.junit.jupiter.api.Test;
import org.tabletest.junit.TableTest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

class PageUtilsTest {

    @Test
    void maxPageSizeConstantIs500() {
        assertEquals(500, PageUtils.MAX_PAGE_SIZE);
    }

    @TableTest("""
            Scenario           | requested   | expectSize
            below min 0        | 0           | 1
            below min negative | -1          | 1
            below min int min  | -2147483648 | 1
            within range 1     | 1           | 1
            within range 50    | 50          | 50
            within range max   | 500         | 500
            above max max+1    | 501         | 500
            above max int max  | 2147483647  | 500
            """)
    void clampSize(int requested, int expectSize) {
        assertThat(PageUtils.clampSize(requested)).as("requested=%s", requested).isEqualTo(expectSize);
    }

    @TableTest("""
            Scenario                 | requested | expectDays
            below min 0              | 0         | 1
            below min negative       | -1        | 1
            heatmap window           | 150       | 150
            within range max         | 365       | 365
            above max                | 366       | 365
            """)
    void clampActivityDays(int requested, int expectDays) {
        assertThat(PageUtils.clampActivityDays(requested)).as("requested=%s", requested).isEqualTo(expectDays);
    }
}
