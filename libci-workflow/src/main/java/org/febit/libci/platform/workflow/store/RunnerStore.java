/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.store;

import org.springframework.stereotype.Component;

import org.febit.libci.platform.common.domain.stub.RunnerStub;
import org.febit.libci.platform.workflow.component.etcd.EtcdFactory;
import org.febit.libci.platform.workflow.component.etcd.HeartbeatLease;
import org.febit.libci.platform.workflow.config.LifecycleHeartbeatProps;
import org.febit.libci.platform.workflow.contract.store.Keys;

import lombok.experimental.Accessors;

@Component
@Accessors(fluent = true)
public class RunnerStore {

    @lombok.Getter
    private final HeartbeatLease<RunnerStub> heartbeat;

    public RunnerStore(EtcdFactory factory, LifecycleHeartbeatProps heartbeatProps) {
        this.heartbeat = factory.<RunnerStub>heartbeatLease()
                .keySchema(Keys.Schemas.RUNNER_HEARTBEAT)
                .ttl(heartbeatProps.runner().ttl())
                .localCacheMaxSize(heartbeatProps.runner().maxSize())
                .build();
    }

}
