/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.model.state;

import org.febit.common.etcd.store.KVRecord;

import org.febit.libci.platform.common.domain.pipeline.PipelineStatus;
import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.common.domain.stub.StageStub;
import org.febit.libci.platform.workflow.contract.state.PipelineState;

import org.jspecify.annotations.Nullable;

import java.util.Optional;

public record PipelineStateRecord(
        PipelineStub key,
        @lombok.With PipelineState value,
        long revision
) implements KVRecord<PipelineStub, PipelineState> {

    public static PipelineStateRecord of(KVRecord<PipelineStub, PipelineState> kv) {
        return new PipelineStateRecord(kv.key(), kv.value(), kv.revision());
    }

    @Nullable
    public static PipelineStateRecord of(Optional<KVRecord<PipelineStub, PipelineState>> kv) {
        return kv.map(PipelineStateRecord::of)
                .orElse(null);
    }

    public StageStub currentStage() {
        return StageStub.of(key, value.stageIid());
    }

    public PipelineStatus status() {
        return value.status();
    }

    public boolean isRunning() {
        return value.status() == PipelineStatus.RUNNING;
    }

    public boolean isTerminal() {
        return value.isTerminal();
    }
}
