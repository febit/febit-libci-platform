/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.api;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.febit.libci.platform.common.domain.stub.RunnerStub;
import org.febit.libci.platform.workflow.component.etcd.HeartbeatLease;
import org.febit.libci.platform.workflow.store.RunnerStore;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RunnerApiTest {

    @Mock
    private RunnerStore runnerStore;
    @Mock
    private HeartbeatLease<RunnerStub> heartbeatLease;

    @InjectMocks
    private RunnerApi api;

    @Test
    void heartbeatTouchesRunnerLease() {
        when(runnerStore.heartbeat()).thenReturn(heartbeatLease);

        var result = api.heartbeat(7L);

        assertTrue(result.isSuccess());
        verify(heartbeatLease).touch(RunnerStub.of(7L));
    }

    @Test
    void stopStopsRunnerLease() {
        when(runnerStore.heartbeat()).thenReturn(heartbeatLease);

        var result = api.stop(7L);

        assertTrue(result.isSuccess());
        verify(heartbeatLease).stop(RunnerStub.of(7L));
    }
}
