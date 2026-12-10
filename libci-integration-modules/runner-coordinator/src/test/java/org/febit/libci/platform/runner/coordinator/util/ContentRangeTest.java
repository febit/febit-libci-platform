/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.util;

import org.tabletest.junit.TableTest;

import static org.assertj.core.api.Assertions.assertThat;

class ContentRangeTest {

    @TableTest("""
            Scenario             | input          | start | endInclusive | expectValid
            full gitlab format   | bytes 0-99/200 | 0     | 99  | true
            without bytes prefix | 0-99/200       | 0     | 99  | true
            without total        | 10-20          | 10    | 20  | true
            null input           |                |       |     | false
            missing dash         | bytes 5/100    |       |     | false
            dash at start        | -9/100         |       |     | false
            dash at end          | 5-/100         |       |     | false
            end before start     | 50-10/200      |       |     | false
            non numeric          | a-b/100        |       |     | false
            whitespace trimmed   | "  bytes 5-8/100  " | 5  | 8   | true
            """)
    void parsesRanges(String input, Long start, Long endInclusive, boolean expectValid) {
        var r = ContentRange.of(input);
        assertThat(r.isValid()).as("valid(%s)", input).isEqualTo(expectValid);
        if (start != null) {
            assertThat(r.start()).as("start(%s)", input).isEqualTo(start);
            assertThat(r.endInclusive()).as("endInclusive(%s)", input).isEqualTo(endInclusive);
        }
    }
}
