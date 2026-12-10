/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.boot.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.support.RestClientHttpServiceGroupConfigurer;

import java.net.http.HttpClient;

@Configuration
@EnableConfigurationProperties(HttpClientProps.class)
@lombok.RequiredArgsConstructor
public class RestClientTimeoutConfigurer implements RestClientHttpServiceGroupConfigurer {

    private final HttpClientProps props;

    @Override
    public void configureGroups(Groups<RestClient.Builder> groups) {
        var factory = requestFactory(props);
        groups.forEachClient((_, builder) -> builder.requestFactory(factory));
    }

    static JdkClientHttpRequestFactory requestFactory(HttpClientProps props) {
        var httpClient = HttpClient.newBuilder()
                .connectTimeout(props.connectTimeout())
                .build();
        var factory = new JdkClientHttpRequestFactory(httpClient);
        factory.setReadTimeout(props.readTimeout());
        return factory;
    }
}
