/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.store;

import io.etcd.jetcd.ByteSequence;
import io.etcd.jetcd.KV;
import io.etcd.jetcd.common.exception.ErrorCode;
import io.etcd.jetcd.common.exception.EtcdExceptionFactory;
import io.etcd.jetcd.kv.GetResponse;
import io.etcd.jetcd.options.GetOption;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import org.febit.common.etcd.store.EtcdAccessor;
import org.febit.lang.UncheckedException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.febit.libci.platform.common.domain.stub.PipelineStub;
import org.febit.libci.platform.workflow.component.etcd.EtcdFactory;
import org.febit.libci.platform.workflow.component.etcd.RuntimeStateUnreadableException;
import org.febit.libci.platform.workflow.contract.state.PipelineState;

import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeoutException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PipelineStoreTest {

    private static final PipelineStub STUB = PipelineStub.of(7L);

    @Mock
    private EtcdFactory factory;
    @Mock
    private EtcdAccessor<PipelineStub, PipelineState> accessor;
    @Mock
    private KV kv;

    private PipelineStore store;

    @BeforeEach
    void setUp() {
        doReturn(accessor).when(factory).accessor(StoreCodecs.PIPELINE);
        store = new PipelineStore(factory);
    }

    @Test
    void translatesUnavailableTransportFailure() {
        when(accessor.get(STUB)).thenThrow(new StatusRuntimeException(Status.UNAVAILABLE));

        assertThatThrownBy(() -> store.find(STUB))
                .isInstanceOf(RuntimeStateUnreadableException.class)
                .hasCauseInstanceOf(StatusRuntimeException.class);
    }

    @Test
    void translatesDeadlineExceeded() {
        when(accessor.get(STUB)).thenThrow(new StatusRuntimeException(Status.DEADLINE_EXCEEDED));

        assertThatThrownBy(() -> store.find(STUB))
                .isInstanceOf(RuntimeStateUnreadableException.class);
    }

    @Test
    void translatesEtcdError() {
        when(accessor.get(STUB)).thenThrow(
                EtcdExceptionFactory.newEtcdException(ErrorCode.UNAVAILABLE, "etcdserver: no leader"));

        assertThatThrownBy(() -> store.find(STUB))
                .isInstanceOf(RuntimeStateUnreadableException.class);
    }

    @Test
    void translatesReadTimeout() {
        when(accessor.get(STUB)).thenThrow(new UncheckedException(
                "Failed to get key", new TimeoutException()));

        assertThatThrownBy(() -> store.find(STUB))
                .isInstanceOf(RuntimeStateUnreadableException.class);
    }

    @Test
    void keepsNonTransportFailure() {
        var boom = new IllegalStateException("boom");
        when(accessor.get(STUB)).thenThrow(boom);

        assertThatThrownBy(() -> store.find(STUB)).isSameAs(boom);
    }

    @Test
    void returnsMissingState() {
        when(accessor.get(STUB)).thenReturn(Optional.empty());
        when(accessor.codec()).thenReturn(StoreCodecs.PIPELINE);
        when(accessor.kv()).thenReturn(kv);
        var resp = getResponse(0);
        when(kv.get(any(ByteSequence.class), any(GetOption.class)))
                .thenReturn(CompletableFuture.completedFuture(resp));

        assertThat(store.find(STUB)).isNull();
    }

    @Test
    void reportsUnreadableWhenPresentButUndecodable() {
        when(accessor.get(STUB)).thenReturn(Optional.empty());
        when(accessor.codec()).thenReturn(StoreCodecs.PIPELINE);
        when(accessor.kv()).thenReturn(kv);
        var resp = getResponse(1);
        when(kv.get(any(ByteSequence.class), any(GetOption.class)))
                .thenReturn(CompletableFuture.completedFuture(resp));

        assertThatThrownBy(() -> store.find(STUB))
                .isInstanceOf(RuntimeStateUnreadableException.class);
    }

    @Test
    void reportsUnreadableWhenExistenceCheckFails() {
        when(accessor.get(STUB)).thenReturn(Optional.empty());
        when(accessor.codec()).thenReturn(StoreCodecs.PIPELINE);
        when(accessor.kv()).thenReturn(kv);
        when(kv.get(any(ByteSequence.class), any(GetOption.class)))
                .thenReturn(CompletableFuture.failedFuture(new StatusRuntimeException(Status.UNAVAILABLE)));

        assertThatThrownBy(() -> store.find(STUB))
                .isInstanceOf(RuntimeStateUnreadableException.class);
    }

    private static GetResponse getResponse(long count) {
        var resp = mock(GetResponse.class);
        when(resp.getCount()).thenReturn(count);
        return resp;
    }
}
