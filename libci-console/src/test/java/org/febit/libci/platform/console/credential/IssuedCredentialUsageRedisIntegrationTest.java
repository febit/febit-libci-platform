/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.credential;

import org.assertj.core.api.InstanceOfAssertFactories;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;

import org.febit.libci.platform.boot.credential.IssuedCredentialUsageRedisReader;
import org.febit.libci.platform.boot.credential.IssuedCredentialUsageRedisSink;
import org.febit.libci.platform.boot.credential.UsageStat;
import org.febit.libci.platform.test.db.RealValkeyTest;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@RealValkeyTest
class IssuedCredentialUsageRedisIntegrationTest {

    private static final String LAST_USED_KEY = "issued_credential:last_used";
    private static final String HOURLY_KEY = "issued_credential:hourly:1001";

    private static String hourOf(long epochSeconds) {
        return String.valueOf(epochSeconds / 3600);
    }

    @Test
    void sinkWritesLastUsedAndHourlyBucket(StringRedisTemplate redis) {
        var lastUsedMs = 1_760_000_000_000L;

        new IssuedCredentialUsageRedisSink(redis).write(Map.of(1001L, new UsageStat(3, lastUsedMs)));

        assertThat(redis.opsForZSet().score(LAST_USED_KEY, "1001")).isEqualTo((double) lastUsedMs);
        assertThat(redis.opsForHash().entries(HOURLY_KEY).values()).containsExactly("3");
    }

    @Test
    void hourlyFieldCarriesFieldLevelTtl(StringRedisTemplate redis) {
        new IssuedCredentialUsageRedisSink(redis).write(Map.of(1001L, new UsageStat(1, System.currentTimeMillis())));

        var hour = hourOf(Instant.now().getEpochSecond()).getBytes(StandardCharsets.UTF_8);
        var ttl = redis.execute((RedisCallback<Object>) connection -> connection.execute(
                "HTTL",
                HOURLY_KEY.getBytes(StandardCharsets.UTF_8),
                "FIELDS".getBytes(StandardCharsets.UTF_8),
                "1".getBytes(StandardCharsets.UTF_8),
                hour
        ));

        assertThat(ttl).isNotNull();
        assertThat(ttl)
                .asInstanceOf(InstanceOfAssertFactories.list(Long.class))
                .first()
                .asInstanceOf(InstanceOfAssertFactories.LONG)
                .isBetween(1L, 86_400L);
    }

    @Test
    void lastUsedNeverGoesBackwardsAcrossFlushes(StringRedisTemplate redis) {
        var sink = new IssuedCredentialUsageRedisSink(redis);

        sink.write(Map.of(1001L, new UsageStat(1, 5_000L)));
        sink.write(Map.of(1001L, new UsageStat(1, 3_000L)));

        assertThat(redis.opsForZSet().score(LAST_USED_KEY, "1001")).isEqualTo(5000d);
    }

    @Test
    void readerReturnsLastUsedAndCurrentHourHitsForKnownIdsOnly(StringRedisTemplate redis) {
        var lastUsedMs = 1_760_000_000_000L;
        new IssuedCredentialUsageRedisSink(redis).write(Map.of(
                1001L, new UsageStat(4, lastUsedMs),
                1002L, new UsageStat(2, lastUsedMs)
        ));

        var result = new IssuedCredentialUsageRedisReader(redis).read(List.of(1001L, 1002L, 9999L));

        assertThat(result).containsOnlyKeys(1001L, 1002L);
        assertThat(result.get(1001L).lastUsedMs()).isEqualTo(lastUsedMs);
        assertThat(result.get(1001L).hitsLastHour()).isEqualTo(4);
        assertThat(result.get(1002L).hitsLastHour()).isEqualTo(2);
    }

    @Test
    void readerOfEmptyBatchSkipsTheRoundTrip(StringRedisTemplate redis) {
        assertThat(new IssuedCredentialUsageRedisReader(redis).read(List.of())).isEmpty();
    }
}
