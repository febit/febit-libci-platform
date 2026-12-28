/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.store;

import io.etcd.jetcd.ByteSequence;
import io.etcd.jetcd.KeyValue;
import org.febit.common.etcd.store.EtcdAccessor;
import org.springframework.stereotype.Component;

import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.workflow.component.etcd.EtcdFactory;
import org.febit.libci.platform.workflow.component.etcd.RuntimeStateReads;
import org.febit.libci.platform.workflow.contract.state.PipelineState;
import org.febit.libci.platform.workflow.model.state.PipelineStateRecord;

import org.jspecify.annotations.Nullable;

@Component
public class PipelineStore {

    private final EtcdAccessor<PipelineStub, PipelineState> accessor;

    public PipelineStore(EtcdFactory factory) {
        this.accessor = factory.accessor(StoreCodecs.PIPELINE);
    }

    public static ByteSequence keyOf(PipelineStub stub) {
        return StoreCodecs.PIPELINE.key().encode(stub);
    }

    @Nullable
    public static PipelineStateRecord decodeOrNull(KeyValue kv) {
        var key = StoreCodecs.PIPELINE.decodeKey(kv);
        if (key == null) {
            return null;
        }
        var value = StoreCodecs.PIPELINE.decodeValue(kv);
        if (value == null) {
            return null;
        }
        return new PipelineStateRecord(key, value, kv.getModRevision());
    }

    @Nullable
    public PipelineStateRecord find(PipelineStub stub) {
        var result = RuntimeStateReads.find(
                accessor, stub, "pipeline runtime state");
        return result == null ? null : new PipelineStateRecord(result.key(), result.value(), result.revision());
    }
}
