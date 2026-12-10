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
import org.febit.lang.util.Lists;
import org.springframework.stereotype.Component;

import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.common.domain.stub.StageStub;
import org.febit.libci.platform.workflow.contract.state.StageState;
import org.febit.libci.platform.workflow.contract.store.Keys;
import org.febit.libci.platform.workflow.model.state.StageStateRecord;

import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.OptionalLong;

@Component
public class StageStore {

    public static final KVCodec<StageStub, StageState> CODEC
            = GenericKVCodec.ofJsonified(Keys.Schemas.STAGE, StageState.class);

    private final EtcdAccessor<StageStub, StageState> accessor;
    private final KV kv;

    public StageStore(EtcdFactory factory) {
        this.accessor = factory.accessor(CODEC);
        this.kv = factory.kv();
    }

    public long put(StageStub stub, StageState state) {
        return accessor.put(stub, state);
    }

    @Nullable
    public StageStateRecord find(StageStub stub) {
        if (stub.stageIid() <= 0) {
            return null;
        }
        var record = RuntimeStateReads.find(accessor, kv, CODEC, stub, "stage runtime state");
        return record == null ? null : StageStateRecord.of(record);
    }

    public OptionalLong cas(StageStub stub, StageState newState, long revision) {
        return accessor.cas(stub, newState, revision);
    }

    public OptionalLong casBatch(List<StageStateRecord> entries) {
        return accessor.casBatch(entries);
    }

    public List<StageStateRecord> listIn(PipelineStub pipe) {
        return Lists.collect(
                accessor.listWithPrefix(Keys.Schemas.STAGES_IN_PIPELINE.format(pipe)),
                e -> new StageStateRecord(e.key(), e.value(), e.revision())
        );
    }
}
