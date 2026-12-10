/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.contract.state;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class CleanupStateTest {

    @Test
    void initIsAllZero() {
        var c = CleanupState.init();
        assertThat(c.reconcileFailures()).isZero();
        assertThat(c.deleteFailures()).isZero();
        assertThat(c.holdoutFallback()).isZero();
        assertThat(c.lastError()).isNull();
        assertThat(c.isInHoldoutFallback()).isFalse();
    }

    @Test
    void reconcileFailureIncrementsAndStamps() {
        var c = CleanupState.init().withReconcileFailure("boom");
        assertThat(c.reconcileFailures()).isEqualTo(1);
        assertThat(c.lastError()).isEqualTo("boom");
        assertThat(c.lastAttemptAtMs()).isPositive();
    }

    @Test
    void deleteFailureIncrementsAndStamps() {
        var c = CleanupState.init().withDeleteFailure("boom");
        assertThat(c.deleteFailures()).isEqualTo(1);
        assertThat(c.lastAttemptAtMs()).isPositive();
    }

    @Test
    void holdoutIncrementsFallback() {
        assertThat(CleanupState.init().markHoldoutFallback().isInHoldoutFallback()).isTrue();
    }

    @Test
    void thresholds() {
        var c = CleanupState.init();
        for (int i = 0; i < CleanupState.RECONCILE_FAILURE_THRESHOLD; i++) {
            c = c.withReconcileFailure("e");
        }
        assertThat(c.isReconcileThresholdMet()).isTrue();

        var d = CleanupState.init();
        for (int i = 0; i < CleanupState.DELETE_FAILURE_THRESHOLD; i++) {
            d = d.withDeleteFailure("e");
        }
        assertThat(d.isDeleteThresholdMet()).isTrue();
    }
}
