/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.access;

import org.junit.jupiter.api.Test;
import org.tabletest.junit.TableTest;

import org.febit.libci.platform.common.domain.auth.ResourceType;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertNull;

class RunnerAccessTest {

    @TableTest("""
            Scenario      | value   | expect
            wire view     | view    | VIEW
            wire manage   | manage  | MANAGE
            name VIEW     | VIEW    | VIEW
            name MANAGE   | MANAGE  | MANAGE
            unknown       | other   |
            """)
    void of(String value, RunnerAccess expect) {
        assertThat(RunnerAccess.of(value))
                .as("value=%s", value)
                .isEqualTo(expect);
    }

    @Test
    void ofNullReturnsNull() {
        assertNull(RunnerAccess.of(null));
    }

    @TableTest("""
            Scenario      | access        | resource
            view          | VIEW          | RUNNER
            manage        | MANAGE        | RUNNER
            """)
    void resource(RunnerAccess access, ResourceType resource) {
        assertThat(access.resource()).isEqualTo(resource);
    }
}
