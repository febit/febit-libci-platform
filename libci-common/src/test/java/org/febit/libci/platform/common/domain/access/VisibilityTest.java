/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.access;

import org.tabletest.junit.TableTest;

import static org.assertj.core.api.Assertions.assertThat;

class VisibilityTest {

    @TableTest("""
            Scenario          | value      | expectVisibility
            upper case        | PRIVATE    | PRIVATE
            lower case        | private    | PRIVATE
            internal          | internal   | INTERNAL
            public            | PUBLIC     | PUBLIC
            unknown           | shared     |
            mixed case        | Private    |
            """)
    void of(String value, Visibility expectVisibility) {
        assertThat(Visibility.of(value))
                .as("value=%s", value)
                .isEqualTo(expectVisibility);
    }
}
