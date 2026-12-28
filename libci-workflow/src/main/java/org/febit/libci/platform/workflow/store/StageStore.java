/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.store;

import org.febit.common.etcd.store.EtcdAccessor;
import org.febit.lang.util.Lists;
import org.springframework.stereotype.Component;

import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.common.domain.stub.StageStub;
import org.febit.libci.platform.workflow.component.etcd.EtcdFactory;
import org.febit.libci.platform.workflow.component.etcd.RuntimeStateReads;
import org.febit.libci.platform.workflow.contract.state.StageState;
import org.febit.libci.platform.workflow.contract.store.Keys;
import org.febit.libci.platform.workflow.model.state.StageStateRecord;

import org.jspecify.annotations.Nullable;

import java.util.List;

@Component
public class StageStore {

    private final EtcdAccessor<StageStub, StageState> accessor;

    public StageStore(EtcdFactory factory) {
        this.accessor = factory.accessor(StoreCodecs.STAGE);
    }

    @Nullable
    public StageStateRecord find(StageStub stub) {
        if (stub.stageIid() <= 0) {
            return null;
        }
        var state = RuntimeStateReads.find(
                accessor, stub, "stage runtime state");
        return state == null ? null : new StageStateRecord(state.key(), state.value(), state.revision());
    }

    public List<StageStateRecord> listIn(PipelineStub pipe) {
        return Lists.collect(
                accessor.listWithPrefix(Keys.Schemas.STAGES_IN_PIPELINE.format(pipe)),
                kv -> new StageStateRecord(kv.key(), kv.value(), kv.revision())
        );
    }
}
