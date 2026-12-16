/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.store;

import io.etcd.jetcd.Client;
import io.etcd.jetcd.KV;
import io.etcd.jetcd.kv.DeleteResponse;
import org.febit.lang.protocol.BusinessException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.workflow.component.etcd.EtcdFactory;

import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class HoldoutStoreDeleteTest {

    @Mock
    private Client client;
    @Mock
    private EtcdFactory factory;
    @Mock
    private KV kv;

    private HoldoutStore store;

    @BeforeEach
    void setUp() {
        when(factory.kv()).thenReturn(kv);
        store = new HoldoutStore(client, factory);
    }

    @Test
    void deletePropagatesPrefixFailure() {
        when(kv.delete(any(), any()))
                .thenReturn(CompletableFuture.failedFuture(new IllegalStateException("etcd down")));

        assertThrows(BusinessException.class, () -> store.delete(PipelineStub.of(1L)));
    }

    @Test
    void deletePropagatesExactKeyFailure() {
        var deleted = CompletableFuture.completedFuture(mock(DeleteResponse.class));
        when(kv.delete(any(), any())).thenReturn(deleted);
        when(kv.delete(any()))
                .thenReturn(CompletableFuture.failedFuture(new IllegalStateException("etcd down")));

        assertThrows(BusinessException.class, () -> store.delete(PipelineStub.of(1L)));
    }
}
