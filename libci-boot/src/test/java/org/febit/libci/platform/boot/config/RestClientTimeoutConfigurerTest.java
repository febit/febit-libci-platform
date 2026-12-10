/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.boot.config;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.MapConfigurationPropertySource;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RestClientTimeoutConfigurerTest {

    private static final Duration CONNECT = Duration.ofSeconds(5);
    private static final Duration READ = Duration.ofSeconds(60);

    @Test
    void bindsTheConfiguredTimeouts() {
        var source = new MapConfigurationPropertySource(Map.of(
                "app.http.client.connect-timeout", "5s",
                "app.http.client.read-timeout", "60s"
        ));

        var props = new Binder(source).bind("app.http.client", HttpClientProps.class).get();

        assertEquals(CONNECT, props.connectTimeout());
        assertEquals(READ, props.readTimeout());
    }

    @Test
    void requestFactoryCarriesBothTimeouts() throws Exception {
        var factory = RestClientTimeoutConfigurer.requestFactory(new HttpClientProps(CONNECT, READ));

        var httpClient = (HttpClient) field(factory, "httpClient");
        assertEquals(CONNECT, httpClient.connectTimeout().orElseThrow());
        assertEquals(READ, field(factory, "readTimeout"));
    }

    private static Object field(Object target, String name) throws Exception {
        var declared = target.getClass().getDeclaredField(name);
        declared.setAccessible(true);
        return declared.get(target);
    }
}
