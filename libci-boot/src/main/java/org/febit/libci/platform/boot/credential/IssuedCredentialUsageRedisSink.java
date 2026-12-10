/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.boot.credential;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.Map;

@Component
@ConditionalOnProperty(prefix = "app.issued-credential.redis-usage", name = "enabled", havingValue = "true")
@lombok.RequiredArgsConstructor
public class IssuedCredentialUsageRedisSink implements IssuedCredentialUsageSink {

    static final long RETENTION_TTL_SECONDS = 86_400L;

    private static final byte[] GT = "GT".getBytes(StandardCharsets.UTF_8);
    private static final byte[] FIELDS = "FIELDS".getBytes(StandardCharsets.UTF_8);
    private static final byte[] ONE = "1".getBytes(StandardCharsets.UTF_8);
    private static final byte[] TTL = String.valueOf(RETENTION_TTL_SECONDS).getBytes(StandardCharsets.UTF_8);

    private final StringRedisTemplate redis;

    @Override
    public void write(Map<Long, UsageStat> batch) {
        var hour = IssuedCredentialUsageRedisKeys.currentHourField().getBytes(StandardCharsets.UTF_8);
        var results = redis.executePipelined((RedisCallback<Object>) connection -> {
            for (var entry : batch.entrySet()) {
                var credentialId = String.valueOf(entry.getKey()).getBytes(StandardCharsets.UTF_8);
                var stat = entry.getValue();
                connection.execute(
                        "ZADD",
                        IssuedCredentialUsageRedisKeys.LAST_USED_KEY.getBytes(StandardCharsets.UTF_8),
                        GT,
                        String.valueOf(stat.lastUsedMs()).getBytes(StandardCharsets.UTF_8),
                        credentialId
                );
                var hourlyKey = (IssuedCredentialUsageRedisKeys.HOURLY_KEY_PREFIX + entry.getKey()).getBytes(StandardCharsets.UTF_8);
                connection.execute(
                        "HINCRBY",
                        hourlyKey,
                        hour,
                        String.valueOf(stat.hitDelta()).getBytes(StandardCharsets.UTF_8)
                );
                connection.execute("HEXPIRE", hourlyKey, TTL, FIELDS, ONE, hour);
            }
            return null;
        });
        for (var result : results) {
            if (result instanceof Exception e) {
                throw new IllegalStateException("Redis usage pipeline command failed", e);
            }
        }
    }
}
