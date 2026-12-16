/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.store;

import io.etcd.jetcd.ByteSequence;
import io.etcd.jetcd.KV;
import io.etcd.jetcd.kv.GetResponse;
import io.etcd.jetcd.options.GetOption;
import org.febit.common.etcd.store.EtcdAccessor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.febit.libci.platform.common.domain.stub.StageStub;
import org.febit.libci.platform.workflow.component.etcd.EtcdFactory;
import org.febit.libci.platform.workflow.component.etcd.RuntimeStateUnreadableException;
import org.febit.libci.platform.workflow.contract.state.StageState;

import java.util.Optional;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StageStoreTest {

    private static final StageStub STUB = new StageStub(7L, 1);

    @Mock
    private EtcdFactory factory;
    @Mock
    private EtcdAccessor<StageStub, StageState> accessor;
    @Mock
    private KV kv;

    private StageStore store;

    @BeforeEach
    void setUp() {
        doReturn(accessor).when(factory).accessor(StoreCodecs.STAGE);
        store = new StageStore(factory);
    }

    @Test
    void skipsInvalidStageIid() {
        assertThat(store.find(new StageStub(7L, 0))).isNull();
    }

    @Test
    void returnsNullWhenAbsent() {
        when(accessor.get(STUB)).thenReturn(Optional.empty());
        when(accessor.codec()).thenReturn(StoreCodecs.STAGE);
        when(accessor.kv()).thenReturn(kv);
        var resp = getResponse(0);
        when(kv.get(any(ByteSequence.class), any(GetOption.class)))
                .thenReturn(CompletableFuture.completedFuture(resp));

        assertThat(store.find(STUB)).isNull();
    }

    @Test
    void reportsUnreadableWhenPresentButUndecodable() {
        when(accessor.get(STUB)).thenReturn(Optional.empty());
        when(accessor.codec()).thenReturn(StoreCodecs.STAGE);
        when(accessor.kv()).thenReturn(kv);
        var resp = getResponse(1);
        when(kv.get(any(ByteSequence.class), any(GetOption.class)))
                .thenReturn(CompletableFuture.completedFuture(resp));

        assertThatThrownBy(() -> store.find(STUB))
                .isInstanceOf(RuntimeStateUnreadableException.class);
    }

    private static GetResponse getResponse(long count) {
        var resp = mock(GetResponse.class);
        when(resp.getCount()).thenReturn(count);
        return resp;
    }
}
