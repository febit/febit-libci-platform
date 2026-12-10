/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.store;

import io.etcd.jetcd.KV;
import io.etcd.jetcd.KeyValue;
import org.febit.common.etcd.store.EtcdAccessor;
import org.febit.common.etcd.store.SidePut;
import org.febit.common.etcd.store.codec.GenericKVCodec;
import org.febit.common.etcd.store.codec.KVCodec;
import org.springframework.stereotype.Component;

import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.workflow.contract.state.PipelineState;
import org.febit.libci.platform.workflow.contract.store.Keys;
import org.febit.libci.platform.workflow.model.state.PipelineStateRecord;

import org.jspecify.annotations.Nullable;

import java.util.OptionalLong;

@Component
public class PipelineStore {

    public static final KVCodec<PipelineStub, PipelineState> CODEC
            = GenericKVCodec.ofJsonified(Keys.Schemas.PIPELINE, PipelineState.class);

    private final EtcdAccessor<PipelineStub, PipelineState> accessor;
    private final KV kv;

    public PipelineStore(EtcdFactory factory) {
        this.accessor = factory.accessor(CODEC);
        this.kv = factory.kv();
    }

    @Nullable
    public static PipelineStateRecord decodeOrNull(KeyValue kv) {
        var key = CODEC.decodeKey(kv);
        if (key == null) {
            return null;
        }
        var value = CODEC.decodeValue(kv);
        if (value == null) {
            return null;
        }
        return new PipelineStateRecord(key, value, kv.getModRevision());
    }

    public OptionalLong putIfAbsent(PipelineStub stub, PipelineState state, SidePut<?, ?>... sidePuts) {
        return accessor.putIfAbsent(stub, state, sidePuts);
    }

    @Nullable
    public PipelineStateRecord find(PipelineStub stub) {
        var record = RuntimeStateReads.find(accessor, kv, CODEC, stub, "pipeline runtime state");
        return record == null ? null : PipelineStateRecord.of(record);
    }

    public OptionalLong cas(
            PipelineStub stub,
            PipelineState newState,
            long revision,
            SidePut<?, ?>... sidePuts
    ) {
        return accessor.cas(stub, newState, revision, sidePuts);
    }
}
