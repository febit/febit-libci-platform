/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.store;

import io.etcd.jetcd.KV;
import org.febit.common.etcd.store.EtcdAccessor;
import org.febit.common.etcd.store.Put;
import org.febit.common.etcd.store.SidePut;
import org.febit.common.etcd.store.codec.GenericKVCodec;
import org.febit.common.etcd.store.codec.KVCodec;
import org.febit.lang.util.Lists;
import org.springframework.stereotype.Component;

import org.febit.libci.platform.common.domain.stub.JobAttemptStub;
import org.febit.libci.platform.common.domain.stub.JobStub;
import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.common.domain.stub.StageStub;
import org.febit.libci.platform.workflow.config.LifecycleHeartbeatProps;
import org.febit.libci.platform.workflow.contract.state.JobState;
import org.febit.libci.platform.workflow.contract.store.Keys;
import org.febit.libci.platform.workflow.model.state.JobStateRecord;

import lombok.experimental.Accessors;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.OptionalLong;

@Component
@Accessors(fluent = true)
public class JobStore {

    public static final KVCodec<JobStub, JobState> CODEC
            = GenericKVCodec.ofJsonified(Keys.Schemas.JOB, JobState.class);

    private final EtcdAccessor<JobStub, JobState> accessor;
    private final KV kv;
    @lombok.Getter
    private final HeartbeatLease<JobStub> heartbeat;

    public JobStore(
            EtcdFactory factory,
            LifecycleHeartbeatProps heartbeatProps
    ) {
        this.accessor = factory.accessor(CODEC);
        this.kv = factory.kv();
        this.heartbeat = factory.<JobStub>heartbeatLease()
                .keySchema(Keys.Schemas.JOB_HEARTBEAT)
                .ttl(heartbeatProps.job().ttl())
                .localCacheMaxSize(heartbeatProps.job().maxSize())
                .build();
    }

    public long put(JobStub stub, JobState state) {
        return accessor.put(stub, state);
    }

    public OptionalLong putBatch(List<Put<JobStub, JobState>> entries, SidePut<?, ?>... sidePuts) {
        return accessor.putBatch(entries, sidePuts);
    }

    @Nullable
    public JobStateRecord find(JobAttemptStub stub) {
        var record = RuntimeStateReads.find(accessor, kv, CODEC, stub.job(), "job runtime state");
        if (record == null || record.value().attempt() != stub.attempt()) {
            return null;
        }
        return JobStateRecord.of(record);
    }

    @Nullable
    public JobStateRecord find(JobStub stub) {
        var record = RuntimeStateReads.find(accessor, kv, CODEC, stub, "job runtime state");
        return record == null ? null : JobStateRecord.of(record);
    }

    public OptionalLong cas(JobStateRecord prev, JobState next, SidePut<?, ?>... sidePuts) {
        return accessor.cas(prev.key(), next, prev.revision(), sidePuts);
    }

    public OptionalLong casBatch(List<JobStateRecord> entries, SidePut<?, ?>... sidePuts) {
        return accessor.casBatch(entries, sidePuts);
    }

    public List<JobStateRecord> listIn(StageStub stage) {
        return Lists.collect(
                accessor.listWithPrefix(Keys.Schemas.JOBS_IN_STAGE.format(stage)),
                JobStateRecord::of
        );
    }

    public List<JobStateRecord> listIn(PipelineStub stub) {
        return Lists.collect(
                accessor.listWithPrefix(Keys.Schemas.JOBS_IN_PIPELINE.format(stub)),
                JobStateRecord::of
        );
    }
}
