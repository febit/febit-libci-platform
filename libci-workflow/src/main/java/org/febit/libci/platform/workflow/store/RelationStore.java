/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.store;

import org.febit.common.etcd.store.EtcdAccessor;
import org.febit.common.etcd.store.KVRecord;
import org.febit.common.etcd.store.codec.GenericKVCodec;
import org.febit.common.etcd.store.codec.KVCodec;
import org.springframework.stereotype.Component;

import org.febit.libci.platform.common.domain.stub.JobStub;
import org.febit.libci.platform.common.domain.stub.RelationStub;
import org.febit.libci.platform.workflow.contract.state.RelationState;
import org.febit.libci.platform.workflow.contract.store.Keys;

import java.util.List;

@Component
public class RelationStore {

    public static final KVCodec<RelationStub, RelationState> CODEC
            = GenericKVCodec.ofJsonified(Keys.Schemas.RELATION, RelationState.class);

    private final EtcdAccessor<RelationStub, RelationState> accessor;

    public RelationStore(EtcdFactory factory) {
        this.accessor = factory.accessor(CODEC);
    }

    public List<KVRecord<RelationStub, RelationState>> listIn(JobStub job) {
        var prefix = Keys.Schemas.RELATIONS_IN_JOB.format(job);
        return accessor.listWithPrefix(prefix);
    }
}
