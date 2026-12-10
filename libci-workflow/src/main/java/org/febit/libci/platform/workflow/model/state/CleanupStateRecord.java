/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.model.state;

import org.febit.common.etcd.store.KVRecord;

import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.workflow.contract.state.CleanupState;

import org.jspecify.annotations.Nullable;

import java.util.Optional;

public record CleanupStateRecord(
        PipelineStub key,
        @lombok.With CleanupState value,
        long revision
) implements KVRecord<PipelineStub, CleanupState> {

    public static CleanupStateRecord of(KVRecord<PipelineStub, CleanupState> kv) {
        return new CleanupStateRecord(kv.key(), kv.value(), kv.revision());
    }

    @Nullable
    public static CleanupStateRecord of(Optional<KVRecord<PipelineStub, CleanupState>> kv) {
        return kv.map(CleanupStateRecord::of)
                .orElse(null);
    }

    public boolean isReconcileThresholdMet() {
        return value.isReconcileThresholdMet();
    }

    public boolean isDeleteThresholdMet() {
        return value.isDeleteThresholdMet();
    }
}
