/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.auth;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.utility.DockerImageName;

import org.febit.libci.platform.common.auth.AccountAuthCache;
import org.febit.libci.platform.common.auth.AccountAuthContext;
import org.febit.libci.platform.common.auth.AccountAuthLoader;
import org.febit.libci.platform.common.cache.JetCacheNames;
import org.febit.libci.platform.common.domain.account.AccountStatus;
import org.febit.libci.platform.console.AppTestBase;
import org.febit.libci.platform.test.db.ValkeyTestServer;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AccountAuthCacheRedisIntegrationTest extends AppTestBase {

    private static final long ACCOUNT_ID = 42L;
    private static final String PASSWORD = "test-pass";

    private static final GenericContainer<?> VALKEY = new GenericContainer<>(DockerImageName.parse(ValkeyTestServer.IMAGE))
            .withExposedPorts(ValkeyTestServer.PORT)
            .withCommand("valkey-server", "--requirepass", PASSWORD);

    @DynamicPropertySource
    static void realValkey(DynamicPropertyRegistry registry) {
        VALKEY.start();
        registry.add("spring.data.redis.host", VALKEY::getHost);
        registry.add("spring.data.redis.port", () -> String.valueOf(VALKEY.getMappedPort(ValkeyTestServer.PORT)));
        registry.add("spring.data.redis.password", () -> PASSWORD);
        registry.add("jetcache.remote.default.type", () -> "redis");
        registry.add("jetcache.remote.default.password", () -> PASSWORD);
        registry.add("jetcache.remote.default.broadcastChannel", () -> "febit-libci-platform");
    }

    @MockitoBean
    AccountAuthLoader loader;

    @Autowired
    AccountAuthCache cache;

    @Autowired
    StringRedisTemplate redis;

    @Test
    void evictClearsL1AndRedisForcingReload() {
        var active = new AccountAuthContext(AccountStatus.ACTIVE, Set.of("PROJECT:VIEW"));
        when(loader.load(ACCOUNT_ID)).thenReturn(active);

        assertThat(cache.load(ACCOUNT_ID).canAuthenticate()).isTrue();
        assertThat(redis.keys(JetCacheNames.ACCOUNT_AUTH + "*")).isNotEmpty();

        when(loader.load(ACCOUNT_ID)).thenReturn(AccountAuthContext.denied());
        assertThat(cache.load(ACCOUNT_ID).canAuthenticate()).isTrue();
        verify(loader, times(1)).load(ACCOUNT_ID);

        cache.evict(ACCOUNT_ID);

        assertThat(redis.keys(JetCacheNames.ACCOUNT_AUTH + "*")).isEmpty();
        assertThat(cache.load(ACCOUNT_ID).canAuthenticate()).isFalse();
        verify(loader, times(2)).load(ACCOUNT_ID);
    }

}
