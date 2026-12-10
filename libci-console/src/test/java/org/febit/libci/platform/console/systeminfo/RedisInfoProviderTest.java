/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.systeminfo;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import org.febit.libci.platform.common.domain.systeminfo.SystemInfoSensitivity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;

class RedisInfoProviderTest {

    @Test
    void exposesConfiguredHostAndPort() {
        var env = new MockEnvironment()
                .withProperty("spring.data.redis.host", "cache.internal")
                .withProperty("spring.data.redis.port", "6380");

        var categories = new RedisInfoProvider(env).categories().toList();

        assertThat(categories).hasSize(1);
        assertThat(categories.getFirst().items())
                .extracting(item -> item.key())
                .containsExactlyInAnyOrder("host", "port");
    }

    @Test
    void fallsBackToTheCacheHostProperty() {
        var env = new MockEnvironment()
                .withProperty("jetcache.remote.default.host", "cache-jet.internal");

        var categories = new RedisInfoProvider(env).categories().toList();

        assertThat(categories).hasSize(1);
        var host = categories.getFirst().items().stream()
                .filter(item -> "host".equals(item.key()))
                .findFirst()
                .orElseThrow();
        assertThat(host.value()).isEqualTo("cache-jet.internal");
    }

    @Test
    void exposesPlaceholderWhenHostAbsent() {
        var categories = new RedisInfoProvider(new MockEnvironment()).categories().toList();

        assertThat(categories).hasSize(1);
        assertEquals("middleware-redis", categories.getFirst().key());
        assertEquals(SystemInfoSensitivity.RESTRICTED, categories.getFirst().sensitivity());
        assertThat(categories.getFirst().items()).isEmpty();
    }
}
