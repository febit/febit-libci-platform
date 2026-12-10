/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.boot.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import org.febit.libci.platform.common.web.ClientIpResolver;

@Configuration(proxyBeanMethods = false)
public class ClientIpConfig {

    @Bean
    public ClientIpResolver clientIpResolver(ClientIpProps props) {
        return ClientIpResolver.of(props.trustedProxies(), props.header());
    }
}
