/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.store;

import io.etcd.jetcd.ByteSequence;
import io.etcd.jetcd.KV;
import io.etcd.jetcd.Txn;
import io.etcd.jetcd.kv.GetResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.febit.libci.platform.workflow.component.etcd.DeadlineKv;

import java.nio.charset.StandardCharsets;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DeadlineKvTest {

    private static final ByteSequence KEY = ByteSequence.from("key", StandardCharsets.UTF_8);
    private static final ByteSequence VALUE = ByteSequence.from("value", StandardCharsets.UTF_8);

    @Mock
    private KV delegate;

    private DeadlineKv kv;

    @BeforeEach
    void setUp() {
        kv = new DeadlineKv(delegate, 20L, 20L);
    }

    @Test
    void timesOutUnresponsiveRead() {
        when(delegate.get(KEY)).thenReturn(new CompletableFuture<>());

        assertThatThrownBy(() -> kv.get(KEY).get(5, TimeUnit.SECONDS))
                .isInstanceOf(ExecutionException.class)
                .hasCauseInstanceOf(TimeoutException.class);
    }

    @Test
    void passesAnsweredReadThrough() {
        var response = mock(GetResponse.class);
        when(delegate.get(KEY)).thenReturn(CompletableFuture.completedFuture(response));

        assertThat(kv.get(KEY).join()).isSameAs(response);
    }

    @Test
    void timesOutUnresponsivePut() {
        when(delegate.put(KEY, VALUE)).thenReturn(new CompletableFuture<>());

        assertThatThrownBy(() -> kv.put(KEY, VALUE).get(5, TimeUnit.SECONDS))
                .isInstanceOf(ExecutionException.class)
                .hasCauseInstanceOf(TimeoutException.class);
    }

    @Test
    void timesOutUnresponsiveCommit() {
        var txn = mock(Txn.class);
        when(delegate.txn()).thenReturn(txn);
        when(txn.commit()).thenReturn(new CompletableFuture<>());

        assertThatThrownBy(() -> kv.txn().commit().get(5, TimeUnit.SECONDS))
                .isInstanceOf(ExecutionException.class)
                .hasCauseInstanceOf(TimeoutException.class);
    }

    @Test
    void keepsCompactWithoutDeadline() {
        when(delegate.compact(1L)).thenReturn(new CompletableFuture<>());

        assertThatThrownBy(() -> kv.compact(1L).get(100, TimeUnit.MILLISECONDS))
                .isInstanceOf(TimeoutException.class);
    }
}
