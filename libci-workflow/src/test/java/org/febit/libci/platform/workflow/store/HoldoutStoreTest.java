/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.store;

import io.etcd.jetcd.Client;
import io.etcd.jetcd.KV;
import io.etcd.jetcd.KeyValue;
import io.etcd.jetcd.kv.GetResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.tabletest.junit.TableTest;

import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.workflow.component.etcd.EtcdFactory;
import org.febit.libci.platform.workflow.component.etcd.RuntimeStateUnreadableException;

import java.util.List;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.febit.common.etcd.store.codec.CodecUtils.bytes;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class HoldoutStoreTest {

    @Mock
    private Client client;
    @Mock
    private EtcdFactory factory;
    @Mock
    private KV kv;

    @TableTest("""
            Scenario             | running                         | expectKey
            pipeline             | /running/pipelines/5/1          | /holdouts/pipelines/5/1
            job nested           | /running/jobs/5/1/stage/1/job/2 | /holdouts/jobs/5/1/stage/1/job/2
            bare prefix          | /running/                       | /holdouts/
            keeps tail structure | /running/pipelines/5/1/cleanup  | /holdouts/pipelines/5/1/cleanup
            """)
    void toHoldoutKey(String running, String expectKey) {
        assertThat(HoldoutStore.toHoldoutKey(running)).as("running=%s", running).isEqualTo(expectKey);
    }

    @Test
    void scanFailurePropagatesInsteadOfEmptyList() {
        when(factory.kv()).thenReturn(kv);
        when(kv.get(any(), any()))
                .thenReturn(CompletableFuture.failedFuture(new IllegalStateException("etcd down")));
        var store = new HoldoutStore(client, factory);

        var error = assertThrows(RuntimeException.class, () -> store.jobs(PipelineStub.of(1L)));

        assertTrue(error.getMessage().contains("Failed to scan holdout prefix"));
    }

    @Test
    void countFailurePropagatesInsteadOfZero() {
        when(factory.kv()).thenReturn(kv);
        when(kv.get(any(), any()))
                .thenReturn(CompletableFuture.failedFuture(new IllegalStateException("etcd down")));
        var store = new HoldoutStore(client, factory);

        var error = assertThrows(RuntimeException.class, store::totalKeys);

        assertTrue(error.getMessage().contains("Failed to count holdout keys"));
    }

    @Test
    void undecodableJobFailsClosedInsteadOfBeingDropped() {
        when(factory.kv()).thenReturn(kv);
        var bad = mock(KeyValue.class);
        when(bad.getKey()).thenReturn(bytes("/holdouts/jobs/1/1/stage/1/job/1/not-a-state"));
        var response = mock(GetResponse.class);
        when(response.getKvs()).thenReturn(List.of(bad));
        when(kv.get(any(), any())).thenReturn(CompletableFuture.completedFuture(response));
        var store = new HoldoutStore(client, factory);

        var error = assertThrows(RuntimeStateUnreadableException.class, () -> store.jobs(PipelineStub.of(1L)));

        assertTrue(error.getMessage().contains("undecodable"));
    }
}
