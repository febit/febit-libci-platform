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

import org.febit.libci.platform.common.cache.JetCacheNames;
import org.febit.libci.platform.common.domain.access.ProjectSpaceRole;
import org.febit.libci.platform.console.AppTestBase;
import org.febit.libci.platform.console.repository.dao.ProjectSpaceMemberDao;
import org.febit.libci.platform.jmodel.po.ProjectSpaceMemberPO;
import org.febit.libci.platform.test.db.ValkeyTestServer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AuthingCacheRedisIntegrationTest extends AppTestBase {

    private static final long SPACE_ID = 21L;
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
    ProjectSpaceMemberDao spaceMemberDao;

    @Autowired
    AuthingCache cache;

    @Autowired
    StringRedisTemplate redis;

    @Test
    void evictClearsL1AndRedisForcingReload() {
        when(spaceMemberDao.findBySpaceAndAccount(SPACE_ID, ACCOUNT_ID)).thenReturn(member(ProjectSpaceRole.OWNER));

        assertThat(cache.spaceRoleOf(SPACE_ID, ACCOUNT_ID)).isEqualTo(ProjectSpaceRole.OWNER);
        assertThat(redis.keys(JetCacheNames.AUTHING_SPACE_ROLE + "*")).isNotEmpty();

        when(spaceMemberDao.findBySpaceAndAccount(SPACE_ID, ACCOUNT_ID)).thenReturn(member(ProjectSpaceRole.USER));
        assertThat(cache.spaceRoleOf(SPACE_ID, ACCOUNT_ID)).isEqualTo(ProjectSpaceRole.OWNER);
        verify(spaceMemberDao, times(1)).findBySpaceAndAccount(SPACE_ID, ACCOUNT_ID);

        cache.evictSpaceRole(SPACE_ID, ACCOUNT_ID);

        assertThat(redis.keys(JetCacheNames.AUTHING_SPACE_ROLE + "*")).isEmpty();
        assertThat(cache.spaceRoleOf(SPACE_ID, ACCOUNT_ID)).isEqualTo(ProjectSpaceRole.USER);
        verify(spaceMemberDao, times(2)).findBySpaceAndAccount(SPACE_ID, ACCOUNT_ID);
    }

    private static ProjectSpaceMemberPO member(ProjectSpaceRole role) {
        var po = new ProjectSpaceMemberPO();
        po.setSpaceId(SPACE_ID);
        po.setRole(role.name());
        return po;
    }
}
