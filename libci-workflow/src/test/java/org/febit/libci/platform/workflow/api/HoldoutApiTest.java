/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.api;

import org.febit.lang.protocol.IResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.workflow.cleanup.HoldoutSyncService;
import org.febit.libci.platform.workflow.store.HoldoutStore;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class HoldoutApiTest {

    @Mock
    private HoldoutStore holdoutStore;
    @Mock
    private HoldoutSyncService syncService;

    @InjectMocks
    private HoldoutApi api;

    @Test
    void deleteDelegatesToHoldoutStore() {
        var result = api.delete(10L);

        assertTrue(result.isSuccess());
        verify(holdoutStore).delete(PipelineStub.of(10L));
    }

    @Test
    void deletePropagatesStoreFailure() {
        when(holdoutStore.delete(PipelineStub.of(10L)))
                .thenThrow(new IllegalStateException("etcd down"));

        assertThrows(IllegalStateException.class, () -> api.delete(10L));
    }

    @Test
    void syncDelegatesToSyncService() {
        var stub = PipelineStub.of(10L);
        when(syncService.sync(stub)).thenReturn(IResponse.ok());

        var result = api.sync(10L);

        assertTrue(result.isSuccess());
        verify(syncService).sync(stub);
    }
}
