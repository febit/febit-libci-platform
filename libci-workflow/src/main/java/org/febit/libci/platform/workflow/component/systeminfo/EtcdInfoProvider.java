/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.component.systeminfo;

import io.etcd.jetcd.ByteSequence;
import io.etcd.jetcd.Client;
import io.etcd.jetcd.options.GetOption;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import org.febit.libci.platform.common.domain.systeminfo.SystemInfoCategory;
import org.febit.libci.platform.common.domain.systeminfo.SystemInfoCategoryVO;
import org.febit.libci.platform.common.domain.systeminfo.SystemInfoConnectivityVO;
import org.febit.libci.platform.common.domain.systeminfo.SystemInfoData;
import org.febit.libci.platform.common.domain.systeminfo.SystemInfoSensitivity;
import org.febit.libci.platform.common.systeminfo.SystemInfoProvider;
import org.febit.libci.platform.common.systeminfo.SystemInfoSupport;
import org.febit.libci.platform.workflow.config.EtcdProps;

import org.jspecify.annotations.Nullable;

import java.net.URI;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

@Order(SystemInfoProvider.ORDER_MIDDLEWARE)
@Component
@lombok.RequiredArgsConstructor
public class EtcdInfoProvider implements SystemInfoProvider {

    private static final String KEY = "middleware-etcd";
    private static final String TITLE = "etcd";
    private static final byte[] PROBE_KEY = {'.'};

    private final ObjectProvider<Client> etcdProvider;
    private final ObjectProvider<EtcdProps> etcdPropsProvider;

    private static SystemInfoConnectivityVO connectivityOf(Client client) {
        return SystemInfoSupport.probe("etcd", () -> {
            client.getKVClient()
                    .get(
                            ByteSequence.from(PROBE_KEY),
                            GetOption.builder().withLimit(1L).withKeysOnly(true).build()
                    )
                    .get(2, TimeUnit.SECONDS);
            return true;
        });
    }

    static @Nullable Duration durationOfMillis(@Nullable Long v) {
        return v != null ? Duration.ofMillis(v) : null;
    }

    static @Nullable List<String> maskEndpoints(@Nullable List<URI> endpoints) {
        if (endpoints == null || endpoints.isEmpty()) {
            return null;
        }
        return endpoints.stream()
                .map(e -> SystemInfoSupport.maskUrl(e.toString()))
                .toList();
    }

    @Override
    public Stream<SystemInfoCategoryVO> categories() {
        var client = etcdProvider.getIfAvailable();
        if (client == null) {
            return Stream.of(SystemInfoCategoryVO.ofUnavailable(EtcdInfo.class));
        }
        return Stream.of(SystemInfoCategoryVO.of(describe(), connectivityOf(client)));
    }

    private EtcdInfo describe() {
        var props = etcdPropsProvider.getIfAvailable();
        if (props == null) {
            return EtcdInfo.builder().build();
        }
        return EtcdInfo.builder()
                .namespace(props.namespace())
                .endpoints(maskEndpoints(props.endpoints()))
                .authUser(props.user())
                .connectTimeout(durationOfMillis(props.connectTimeoutMillis()))
                .keepaliveTimeout(durationOfMillis(props.keepaliveTimeoutMillis()))
                .readTimeout(durationOfMillis(props.readTimeoutMillis()))
                .writeTimeout(durationOfMillis(props.writeTimeoutMillis()))
                .build();
    }

    @SystemInfoCategory(key = KEY, title = TITLE, sensitivity = SystemInfoSensitivity.RESTRICTED)
    @lombok.Builder(
            builderClassName = "Builder"
    )
    public record EtcdInfo(
            String namespace,
            @Nullable List<String> endpoints,
            @Nullable String authUser,
            @Nullable Duration connectTimeout,
            @Nullable Duration keepaliveTimeout,
            @Nullable Duration readTimeout,
            @Nullable Duration writeTimeout
    ) implements SystemInfoData {
    }
}
