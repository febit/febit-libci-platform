/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.store;

import org.febit.common.etcd.store.EtcdAccessor;
import org.springframework.stereotype.Component;

import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.workflow.component.etcd.EtcdFactory;
import org.febit.libci.platform.workflow.component.etcd.RuntimeStateReads;
import org.febit.libci.platform.workflow.contract.state.CleanupState;
import org.febit.libci.platform.workflow.model.state.CleanupStateRecord;

import org.jspecify.annotations.Nullable;

import java.util.OptionalLong;

@Component
public class CleanupStore {

    private final EtcdAccessor<PipelineStub, CleanupState> accessor;

    public CleanupStore(EtcdFactory factory) {
        this.accessor = factory.accessor(StoreCodecs.CLEANUP);
    }

    @Nullable
    public CleanupStateRecord find(PipelineStub stub) {
        var state = RuntimeStateReads.find(accessor, stub, "cleanup runtime state");
        return state == null ? null : new CleanupStateRecord(state.key(), state.value(), state.revision());
    }

    public OptionalLong cas(PipelineStub stub, CleanupState state, long revision) {
        return accessor.cas(stub, state, revision);
    }
}
