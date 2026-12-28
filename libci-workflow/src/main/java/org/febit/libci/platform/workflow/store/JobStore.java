/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.store;

import io.etcd.jetcd.KeyValue;
import org.febit.common.etcd.store.EtcdAccessor;
import org.febit.lang.util.Lists;
import org.springframework.stereotype.Component;

import org.febit.libci.platform.common.domain.stub.JobAttemptStub;
import org.febit.libci.platform.common.domain.stub.JobStub;
import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.common.domain.stub.StageStub;
import org.febit.libci.platform.workflow.component.etcd.EtcdFactory;
import org.febit.libci.platform.workflow.component.etcd.HeartbeatLease;
import org.febit.libci.platform.workflow.component.etcd.RuntimeStateReads;
import org.febit.libci.platform.workflow.config.LifecycleHeartbeatProps;
import org.febit.libci.platform.workflow.contract.state.JobState;
import org.febit.libci.platform.workflow.contract.store.Keys;
import org.febit.libci.platform.workflow.model.state.JobStateRecord;

import lombok.experimental.Accessors;
import org.jspecify.annotations.Nullable;

import java.util.List;

@Component
@Accessors(fluent = true)
public class JobStore {

    private final EtcdAccessor<JobStub, JobState> accessor;
    @lombok.Getter
    private final HeartbeatLease<JobStub> heartbeat;

    public JobStore(
            EtcdFactory factory,
            LifecycleHeartbeatProps heartbeatProps
    ) {
        this.accessor = factory.accessor(StoreCodecs.JOB);
        this.heartbeat = factory.<JobStub>heartbeatLease()
                .keySchema(Keys.Schemas.JOB_HEARTBEAT)
                .ttl(heartbeatProps.job().ttl())
                .localCacheMaxSize(heartbeatProps.job().maxSize())
                .build();
    }

    @Nullable
    public static JobStateRecord decodeOrNull(KeyValue kv) {
        var key = StoreCodecs.JOB.decodeKey(kv);
        if (key == null) {
            return null;
        }
        var value = StoreCodecs.JOB.decodeValue(kv);
        if (value == null) {
            return null;
        }
        return new JobStateRecord(key, value, kv.getModRevision());
    }

    @Nullable
    public JobStateRecord find(JobAttemptStub stub) {
        var result = RuntimeStateReads.find(accessor, stub.job(), "job runtime state");
        if (result == null || result.value().attempt() != stub.attempt()) {
            return null;
        }
        return new JobStateRecord(result.key(), result.value(), result.revision());
    }

    @Nullable
    public JobStateRecord find(JobStub stub) {
        var result = RuntimeStateReads.find(accessor, stub, "job runtime state");
        return result == null ? null : new JobStateRecord(result.key(), result.value(), result.revision());
    }

    public List<JobStateRecord> listIn(StageStub stage) {
        return Lists.collect(
                accessor.listWithPrefix(Keys.Schemas.JOBS_IN_STAGE.format(stage)),
                kv -> new JobStateRecord(kv.key(), kv.value(), kv.revision())
        );
    }

    public List<JobStateRecord> listIn(PipelineStub stub) {
        return Lists.collect(
                accessor.listWithPrefix(Keys.Schemas.JOBS_IN_PIPELINE.format(stub)),
                kv -> new JobStateRecord(kv.key(), kv.value(), kv.revision())
        );
    }
}
