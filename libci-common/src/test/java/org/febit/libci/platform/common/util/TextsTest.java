/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.util;

import org.junit.jupiter.api.Test;
import org.tabletest.junit.TableTest;

import static org.assertj.core.api.Assertions.assertThat;

class TextsTest {

    @Test
    void firstLineTakesFirstOfMultiline() {
        assertThat(Texts.firstLine("line1\nline2\nline3")).isEqualTo("line1");
        assertThat(Texts.firstLine("value\n")).isEqualTo("value");
    }

    @Test
    void firstLineTrims() {
        assertThat(Texts.firstLine("  spaced  \nrest")).isEqualTo("spaced");
    }

    @Test
    void firstLineNullAndBlank() {
        assertThat(Texts.firstLine(null)).isNull();
        assertThat(Texts.firstLine("")).isNull();
        assertThat(Texts.firstLine("   \n  ")).isNull();
    }

    @Test
    void abbreviateEmpty() {
        assertThat(Texts.abbreviate("", 8)).isEmpty();
    }

    @TableTest("""
            Scenario  | input      | max | expect
            short     | abc        | 8   | abc
            exact     | abcdefgh   | 8   | abcdefgh
            over-long | abcdefghij | 8   | abcdefgh...
            """)
    void abbreviate(String input, int max, String expect) {
        assertThat(Texts.abbreviate(input, max))
                .as("input=%s max=%d", input, max)
                .isEqualTo(expect);
    }
}
