/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.systeminfo;

import org.springframework.core.annotation.Order;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import org.febit.libci.platform.common.domain.systeminfo.SystemInfoCategory;
import org.febit.libci.platform.common.domain.systeminfo.SystemInfoCategoryVO;
import org.febit.libci.platform.common.domain.systeminfo.SystemInfoData;
import org.febit.libci.platform.common.domain.systeminfo.SystemInfoSensitivity;
import org.febit.libci.platform.common.systeminfo.SystemInfoProvider;

import org.jspecify.annotations.Nullable;

import java.util.stream.Stream;

@Order(SystemInfoProvider.ORDER_MIDDLEWARE)
@Component
@lombok.RequiredArgsConstructor
public class RedisInfoProvider implements SystemInfoProvider {

    private static final String KEY = "middleware-redis";
    private static final String TITLE = "Redis";
    private static final String REDIS_HOST_PROP_PRIMARY = "spring.data.redis.host";
    private static final String REDIS_HOST_PROP_FALLBACK = "jetcache.remote.default.host";
    private static final String REDIS_PORT_PROP = "spring.data.redis.port";
    private static final int REDIS_DEFAULT_PORT = 6379;

    private final Environment env;

    @Nullable
    private String resolveHost() {
        String host = env.getProperty(REDIS_HOST_PROP_PRIMARY);
        if (host == null || host.isBlank()) {
            host = env.getProperty(REDIS_HOST_PROP_FALLBACK);
        }
        return host;
    }

    private int resolvePort() {
        return env.getProperty(REDIS_PORT_PROP, Integer.class, REDIS_DEFAULT_PORT);
    }

    @Override
    public Stream<SystemInfoCategoryVO> categories() {
        var host = resolveHost();
        if (host == null || host.isBlank()) {
            return Stream.of(SystemInfoCategoryVO.ofUnavailable(RedisInfo.class));
        }
        return Stream.of(SystemInfoCategoryVO.of(
                RedisInfo.builder()
                        .host(host)
                        .port(resolvePort())
                        .build()
        ));
    }

    @SystemInfoCategory(key = KEY, title = TITLE, sensitivity = SystemInfoSensitivity.RESTRICTED)
    @lombok.Builder(
            builderClassName = "Builder"
    )
    public record RedisInfo(
            String host,
            int port
    ) implements SystemInfoData {
    }
}
