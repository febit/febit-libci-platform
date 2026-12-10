/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.store;

import io.etcd.jetcd.KV;
import org.febit.common.etcd.store.EtcdAccessor;
import org.febit.common.etcd.store.codec.GenericKVCodec;
import org.febit.common.etcd.store.codec.KVCodec;
import org.springframework.stereotype.Component;

import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.workflow.contract.state.CleanupState;
import org.febit.libci.platform.workflow.contract.store.Keys;
import org.febit.libci.platform.workflow.model.state.CleanupStateRecord;

import org.jspecify.annotations.Nullable;

import java.util.OptionalLong;

@Component
public class CleanupStore {

    public static final KVCodec<PipelineStub, CleanupState> CODEC
            = GenericKVCodec.ofJsonified(Keys.Schemas.PIPELINE_CLEANUP, CleanupState.class);

    private final EtcdAccessor<PipelineStub, CleanupState> accessor;
    private final KV kv;

    public CleanupStore(EtcdFactory factory) {
        this.accessor = factory.accessor(CODEC);
        this.kv = factory.kv();
    }

    @Nullable
    public CleanupStateRecord find(PipelineStub stub) {
        var record = RuntimeStateReads.find(accessor, kv, CODEC, stub, "cleanup runtime state");
        return record == null ? null : CleanupStateRecord.of(record);
    }

    public long put(PipelineStub stub, CleanupState state) {
        return accessor.put(stub, state);
    }

    public OptionalLong cas(PipelineStub stub, CleanupState state, long revision) {
        return accessor.cas(stub, state, revision);
    }
}
