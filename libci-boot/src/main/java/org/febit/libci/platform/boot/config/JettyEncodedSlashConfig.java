/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.boot.config;

import org.eclipse.jetty.http.UriCompliance;
import org.eclipse.jetty.server.HttpConnectionFactory;
import org.springframework.boot.jetty.JettyServerCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@Configuration(proxyBeanMethods = false)
public class JettyEncodedSlashConfig {

    @Bean
    public JettyServerCustomizer jettyServerCustomizer() {
        return server -> {
            for (var connector : server.getConnectors()) {
                for (var factory : connector.getConnectionFactories()) {
                    if (factory instanceof HttpConnectionFactory http) {
                        http.getHttpConfiguration().setUriCompliance(UriCompliance.JETTY_11);
                        log.info("[Jetty] Override UriCompliance to JETTY_11");
                    }
                }
            }
        };
    }
}
