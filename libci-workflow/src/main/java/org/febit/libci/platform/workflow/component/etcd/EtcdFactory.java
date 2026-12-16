/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.component.etcd;

import com.github.benmanes.caffeine.cache.Caffeine;
import io.etcd.jetcd.Client;
import io.etcd.jetcd.KV;
import io.micrometer.core.instrument.MeterRegistry;
import org.febit.common.caffeine.CaffeineThrottle;
import org.febit.common.etcd.store.EtcdAccessor;
import org.febit.common.etcd.store.EtcdMetrics;
import org.febit.common.etcd.store.codec.GenericKVCodec;
import org.febit.common.etcd.store.codec.KVCodec;
import org.febit.lang.util.PatternFormatter;
import org.springframework.stereotype.Component;

import org.febit.libci.platform.workflow.config.EtcdProps;
import org.febit.libci.platform.workflow.contract.state.HeartbeatShared;

import lombok.extern.slf4j.Slf4j;

import java.time.Duration;

@Slf4j
@Component
public class EtcdFactory {

    private static final Duration MIN_HEARTBEAT_TTL = Duration.ofSeconds(1);

    private final Client client;
    private final KV kv;
    private final EtcdMetrics metrics;
    private final EtcdProps props;

    public EtcdFactory(
            Client client,
            MeterRegistry registry,
            EtcdProps props
    ) {
        this.client = client;
        this.kv = new DeadlineKv(client.getKVClient(), props.readTimeoutMillis(), props.writeTimeoutMillis());
        this.metrics = new EtcdMetrics(registry);
        this.props = props;
    }

    public KV kv() {
        return kv;
    }

    public <K, V> EtcdAccessor<K, V> accessor(KVCodec<K, V> codec) {
        return EtcdAccessor.<K, V>builder()
                .kv(kv)
                .watch(client.getWatchClient())
                .codec(codec)
                .metrics(metrics)
                .build();
    }

    @lombok.Builder(
            builderClassName = "HeartbeatLeaseBuilder",
            builderMethodName = "heartbeatLease"
    )
    private <K> HeartbeatLease<K> heartbeatLease0(
            @lombok.NonNull PatternFormatter<K> keySchema,
            @lombok.NonNull Duration ttl,
            @lombok.NonNull Integer localCacheMaxSize
    ) {
        if (ttl.compareTo(MIN_HEARTBEAT_TTL) < 0) {
            log.warn("[Etcd] Heartbeat TTL is too small ttl={}, setting to {}", ttl, MIN_HEARTBEAT_TTL);
            ttl = MIN_HEARTBEAT_TTL;
        }

        var window = ttl.dividedBy(5);
        var expireAfterAccess = window.multipliedBy(2);

        var cacheBuilder = Caffeine.newBuilder()
                .expireAfterAccess(expireAfterAccess)
                .maximumSize(localCacheMaxSize);
        var throttle = CaffeineThrottle.<K>create(window, cacheBuilder);

        var codec = GenericKVCodec.ofJsonified(keySchema, HeartbeatShared.class);
        var accessor = accessor(codec);
        return HeartbeatLease.of(
                client.getLeaseClient(),
                throttle,
                accessor,
                ttl.toSeconds(),
                Duration.ofMillis(props.writeTimeoutMillis())
        );
    }
}
