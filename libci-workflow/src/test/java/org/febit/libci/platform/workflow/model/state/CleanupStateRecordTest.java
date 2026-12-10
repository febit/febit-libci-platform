/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.model.state;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.workflow.contract.state.CleanupState;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CleanupStateRecordTest {

    private static CleanupState reconcileFailures(int n) {
        var s = CleanupState.init();
        for (int i = 0; i < n; i++) {
            s = s.withReconcileFailure("e");
        }
        return s;
    }

    @Test
    void thresholdDelegatesToValue() {
        var rec = new CleanupStateRecord(PipelineStub.of(1L), CleanupState.init(), 1L);
        assertFalse(rec.isReconcileThresholdMet());
        assertFalse(rec.isDeleteThresholdMet());

        var met = new CleanupStateRecord(PipelineStub.of(1L), reconcileFailures(5), 1L);
        assertTrue(met.isReconcileThresholdMet());
    }
}
