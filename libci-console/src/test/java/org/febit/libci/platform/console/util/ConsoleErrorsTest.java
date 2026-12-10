/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.util;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ConsoleErrorsTest {

    @Test
    void allStatusesAreValidHttp() {
        for (var e : ConsoleErrors.values()) {
            assertThat(e.getStatus())
                    .as("code=%s", e.name())
                    .isBetween(100, 599);
        }
    }

    @Test
    void knownStatusMappings() {
        assertThat(ConsoleErrors.CONSOLE_MFA_CHALLENGE_INVALID.getStatus()).isEqualTo(401);
        assertThat(ConsoleErrors.CONSOLE_ACCESS_DENIED.getStatus()).isEqualTo(403);
        assertThat(ConsoleErrors.CONSOLE_REPO_NOT_FOUND.getStatus()).isEqualTo(404);
        assertThat(ConsoleErrors.CONSOLE_REPO_ARCHIVED.getStatus()).isEqualTo(422);
        assertThat(ConsoleErrors.CONSOLE_REPO_STATE_CONFLICT.getStatus()).isEqualTo(409);
        assertThat(ConsoleErrors.CONSOLE_INTERNAL.getStatus()).isEqualTo(500);
    }
}
