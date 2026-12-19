/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.model;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ReconcileErrorsTest {

    @Test
    void keepsReconcilePrefix() {
        for (var e : ReconcileErrors.values()) {
            assertThat(e.name())
                    .as("code=%s", e.name())
                    .startsWith("RECONCILE_");
        }
    }

    @Test
    void allStatusesAreNotFound() {
        for (var e : ReconcileErrors.values()) {
            assertThat(e.getStatus()).isEqualTo(404);
        }
    }
}
