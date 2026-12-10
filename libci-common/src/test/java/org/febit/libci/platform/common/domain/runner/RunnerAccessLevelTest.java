/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.runner;

import org.junit.jupiter.api.Test;
import org.tabletest.junit.TableTest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

class RunnerAccessLevelTest {

    @TableTest("""
            Scenario       | value         | expectLevel   | expectValue
            name           | NOT_PROTECTED | NOT_PROTECTED | not_protected
            wire value     | not_protected | NOT_PROTECTED | not_protected
            protected name | REF_PROTECTED | REF_PROTECTED | ref_protected
            protected wire | ref_protected | REF_PROTECTED | ref_protected
            unknown        | nope          |               |
            """)
    void resolvesByNameOrWireValue(String value, RunnerAccessLevel expectLevel, String expectValue) {
        var level = RunnerAccessLevel.of(value);

        assertThat(level).as("of(%s)", value).isEqualTo(expectLevel);
        if (level != null) {
            assertThat(level.getValue()).as("value of %s", level).isEqualTo(expectValue);
        }
    }

    @Test
    void resolvesEveryValueByWireValue() {
        for (var level : RunnerAccessLevel.values()) {
            assertSame(level, RunnerAccessLevel.of(level.getValue()));
        }
    }
}
