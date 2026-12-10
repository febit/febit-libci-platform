/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.config;

import org.h2.jdbcx.JdbcConnectionPool;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import org.febit.libci.platform.runner.coordinator.service.dispatch.ScheduledJobQueue;

@Configuration(proxyBeanMethods = false)
public class ScheduledJobStoreConfig {

    @Bean
    public ScheduledJobQueue scheduledJobQueue(JobFetchProps props) {
        var h2 = props.h2();
        var pool = JdbcConnectionPool.create(h2.url(), h2.username(), h2.password().reveal());
        pool.setMaxConnections(h2.maxConnections());
        return new ScheduledJobQueue(pool);
    }
}
