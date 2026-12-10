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

import org.febit.libci.platform.common.credential.CredentialUsage;
import org.febit.libci.platform.common.credential.IssuedCredentialUsageReader;

import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * <p>{@code ZMSCORE} scores arrive already deserialized as {@link Double}, not as raw bytes.
 */
@Component
@ConditionalOnProperty(prefix = "app.issued-credential.redis-usage", name = "enabled", havingValue = "true")
@lombok.RequiredArgsConstructor
public class IssuedCredentialUsageRedisReader implements IssuedCredentialUsageReader {

    private final StringRedisTemplate redis;

    @Override
    @SuppressWarnings("unchecked")
    public Map<Long, CredentialUsage> read(Collection<Long> credentialIds) {
        if (credentialIds.isEmpty()) {
            return Map.of();
        }
        var ids = credentialIds.stream().distinct().toList();
        var hour = IssuedCredentialUsageRedisKeys.currentHourField().getBytes(StandardCharsets.UTF_8);
        var lastUsedScores = (List<Double>) redis.execute(
                (RedisCallback<Object>) connection -> connection.execute("ZMSCORE", zmscoreArgs(ids))
        );
        var hitsInHour = redis.executePipelined((RedisCallback<Object>) connection -> {
            for (var credentialId : ids) {
                connection.hashCommands().hGet(
                        (IssuedCredentialUsageRedisKeys.HOURLY_KEY_PREFIX + credentialId).getBytes(StandardCharsets.UTF_8),
                        hour
                );
            }
            return null;
        });
        var result = HashMap.<Long, CredentialUsage>newHashMap(ids.size());
        for (var index = 0; index < ids.size(); index++) {
            var lastUsed = lastUsedScores == null ? null : lastUsedScores.get(index);
            var hits = hitsInHour.get(index);
            if (lastUsed == null && hits == null) {
                continue;
            }
            result.put(ids.get(index), new CredentialUsage(
                    lastUsed == null ? 0L : lastUsed.longValue(),
                    hits == null ? 0L : parseHits(hits)
            ));
        }
        return result;
    }

    private static byte[][] zmscoreArgs(List<Long> ids) {
        var args = new byte[ids.size() + 1][];
        args[0] = IssuedCredentialUsageRedisKeys.LAST_USED_KEY.getBytes(StandardCharsets.UTF_8);
        for (var index = 0; index < ids.size(); index++) {
            args[index + 1] = String.valueOf(ids.get(index)).getBytes(StandardCharsets.UTF_8);
        }
        return args;
    }

    private static long parseHits(Object raw) {
        if (raw instanceof byte[] bytes) {
            return Long.parseLong(new String(bytes, StandardCharsets.UTF_8));
        }
        if (raw instanceof String text) {
            return Long.parseLong(text);
        }
        if (raw instanceof Exception e) {
            throw new IllegalStateException("Failed to read hit count from Redis", e);
        }
        throw new IllegalStateException("Unexpected HGET result type: " + raw.getClass().getName());
    }
}
