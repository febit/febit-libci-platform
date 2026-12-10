/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.boot.config;

import org.flywaydb.core.Flyway;
import org.springframework.boot.flyway.autoconfigure.FlywayMigrationStrategy;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class FlywayConfig {

    @Bean
    FlywayMigrationStrategy flywayMigrationStrategy(FlywayProps props) {
        return switch (props.mode()) {
            case MIGRATE -> Flyway::migrate;
            case VALIDATE -> Flyway::validate;
            case NOOP -> _ -> {
            };
        };
    }
}
