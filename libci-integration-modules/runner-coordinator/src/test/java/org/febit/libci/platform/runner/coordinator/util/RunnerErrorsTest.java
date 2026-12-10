/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.util;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class RunnerErrorsTest {

    @Test
    void allStatusesAreValidHttp() {
        for (var e : RunnerErrors.values()) {
            assertThat(e.getStatus())
                    .as("code=%s", e.name())
                    .isBetween(100, 599);
        }
    }

    @Test
    void allCodesKeepRunnerPrefix() {
        for (var e : RunnerErrors.values()) {
            assertThat(e.name())
                    .as("code=%s", e.name())
                    .startsWith("RUNNER_");
        }
    }
}
