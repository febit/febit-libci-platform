/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.model.state;

import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.workflow.contract.state.CleanupState;
import org.febit.libci.platform.workflow.contract.state.StateCell;

public record CleanupStateRecord(
        PipelineStub key,
        CleanupState value,
        long version
) implements StateCell<PipelineStub, CleanupState> {

    public static CleanupStateRecord of(PipelineStub key, CleanupState value, long version) {
        return new CleanupStateRecord(key, value, version);
    }

    @Override
    public StateCell<PipelineStub, CleanupState> withValue(CleanupState next) {
        return new CleanupStateRecord(key, next, version);
    }

    @Override
    public StateCell<PipelineStub, CleanupState> withVersion(long version) {
        return new CleanupStateRecord(key, value, version);
    }

    public boolean isReconcileThresholdMet() {
        return value.isReconcileThresholdMet();
    }

    public boolean isDeleteThresholdMet() {
        return value.isDeleteThresholdMet();
    }
}
