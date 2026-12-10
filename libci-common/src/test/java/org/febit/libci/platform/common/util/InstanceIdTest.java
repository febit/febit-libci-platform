/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.util;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class InstanceIdTest {

    @Test
    void getReturnsStableNonBlankId() {
        var id = InstanceId.get();
        assertThat(id).isNotBlank();
        // Resolved once per process: stable across calls, safe as a single token/path segment.
        assertThat(id).isEqualTo(InstanceId.get());
        assertThat(id).doesNotContain(" ");
    }

    @Test
    void idCarriesPidAndRandomSuffixForUniqueness() {
        var id = InstanceId.get();
        var parts = id.split("-", -1);

        assertThat(parts).hasSizeGreaterThanOrEqualTo(3);
        assertThat(parts[parts.length - 1]).hasSize(16).matches("[0-9a-f]{16}");
        // The PID participates so multiple JVMs on one host cannot collide.
        assertThat(id).contains("-" + ProcessHandle.current().pid() + "-");
    }
}
