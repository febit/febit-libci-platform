/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.config;

import io.etcd.jetcd.ByteSequence;
import io.etcd.jetcd.Client;
import io.etcd.jetcd.Lease;
import io.etcd.jetcd.Watch;
import org.apache.commons.lang3.StringUtils;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.nio.charset.StandardCharsets;
import java.time.Duration;

@EnableScheduling
@Configuration(proxyBeanMethods = false)
@lombok.RequiredArgsConstructor
public class EtcdConfig {

    private final EtcdProps props;

    private static ByteSequence ofBytes(String str) {
        return ByteSequence.from(str, StandardCharsets.UTF_8);
    }

    @Bean(destroyMethod = "close")
    public Client etcdClient() {
        var builder = Client.builder()
                .endpoints(props.endpoints())
                .connectTimeout(Duration.ofMillis(props.connectTimeoutMillis()))
                .keepaliveTimeout(Duration.ofMillis(props.keepaliveTimeoutMillis()));

        if (StringUtils.isNotEmpty(props.namespace())) {
            builder.namespace(ofBytes(props.namespace()));
        }

        var password = props.password();
        if (StringUtils.isNotEmpty(props.user())
                && password != null && !password.isEmpty()) {
            builder.user(ofBytes(props.user()));
            builder.password(ofBytes(password.reveal()));
        }
        return builder.build();
    }

    @Bean
    public Lease etcdLease(Client client) {
        return client.getLeaseClient();
    }

    @Bean(destroyMethod = "close")
    public Watch etcdWatch(Client client) {
        return client.getWatchClient();
    }
}
