/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.component.systeminfo;

import io.etcd.jetcd.ByteSequence;
import io.etcd.jetcd.Client;
import io.etcd.jetcd.KV;
import io.etcd.jetcd.kv.GetResponse;
import io.etcd.jetcd.options.GetOption;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

import org.febit.libci.platform.common.domain.systeminfo.SystemInfoCategoryVO;
import org.febit.libci.platform.common.domain.systeminfo.SystemInfoConnectivityStatus;
import org.febit.libci.platform.common.domain.systeminfo.SystemInfoSensitivity;
import org.febit.libci.platform.workflow.config.EtcdProps;

import java.net.URI;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.febit.libci.platform.test.mock.GenericMocks.mockProvider;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class EtcdInfoProviderTest {

    @Test
    void durationOfMillisWrapsNonnullAndNullsNull() {
        assertNull(EtcdInfoProvider.durationOfMillis(null));
        assertEquals(Duration.ofMillis(1000), EtcdInfoProvider.durationOfMillis(1000L));
    }

    @Test
    void maskEndpointsStripsCredentialsAndKeepsOneEntryPerEndpoint() {
        assertNull(EtcdInfoProvider.maskEndpoints(null));
        assertNull(EtcdInfoProvider.maskEndpoints(List.of()));

        var masked = EtcdInfoProvider.maskEndpoints(List.of(
                URI.create("https://user:pass@etcd:2379"),
                URI.create("http://etcd-2:2379")));

        assertThat(masked).containsExactly("https://***:***@etcd:2379", "http://etcd-2:2379");
    }

    @Test
    void exposesPlaceholderWhenClientAbsent() {
        var cats = new EtcdInfoProvider(clientProvider(null), propsProvider()).categories().toList();

        assertThat(cats).hasSize(1);
        SystemInfoCategoryVO cat = cats.get(0);
        assertEquals("middleware-etcd", cat.key());
        assertEquals(SystemInfoSensitivity.RESTRICTED, cat.sensitivity());
        assertThat(cat.items()).isEmpty();
    }

    @Test
    void reportsConnectivityAndMaskedEndpointsWhenWired() {
        var props = new EtcdProps(
                List.of(URI.create("https://admin:secret@etcd:2379")),
                "admin", null, "libci", 5000L, 30000L, 5000L, 10000L
        );

        var cat = new EtcdInfoProvider(clientProvider(probeableClient()), propsProvider(props))
                .categories()
                .findFirst()
                .orElseThrow();

        assertThat(cat.connectivity()).isNotNull();
        assertEquals(SystemInfoConnectivityStatus.OK, cat.connectivity().status());
        assertThat(cat.items()).isNotEmpty();
    }

    private static Client probeableClient() {
        var kv = mock(KV.class);
        when(kv.get(any(ByteSequence.class), any(GetOption.class)))
                .thenReturn(CompletableFuture.completedFuture(mock(GetResponse.class)));
        var client = mock(Client.class);
        when(client.getKVClient()).thenReturn(kv);
        return client;
    }

    private static ObjectProvider<Client> clientProvider(Client client) {
        var provider = mockProvider(Client.class);
        when(provider.getIfAvailable()).thenReturn(client);
        return provider;
    }

    private static ObjectProvider<EtcdProps> propsProvider() {
        return mockProvider(EtcdProps.class);
    }

    private static ObjectProvider<EtcdProps> propsProvider(EtcdProps props) {
        var provider = mockProvider(EtcdProps.class);
        when(provider.getIfAvailable()).thenReturn(props);
        return provider;
    }
}
