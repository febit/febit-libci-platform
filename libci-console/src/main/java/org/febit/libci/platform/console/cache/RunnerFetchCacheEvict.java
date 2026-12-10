/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.cache;

import com.alicp.jetcache.Cache;
import com.alicp.jetcache.CacheManager;
import com.alicp.jetcache.anno.CacheType;
import com.alicp.jetcache.template.QuickConfig;
import org.springframework.stereotype.Component;

import org.febit.libci.platform.common.cache.JetCacheNames;

import java.time.Duration;

@Component
public class RunnerFetchCacheEvict {

    private final Cache<Long, Object> criteriaCache;

    public RunnerFetchCacheEvict(CacheManager cacheManager) {
        var config = QuickConfig.newBuilder(JetCacheNames.RUNNER_FETCH_CRITERIA)
                .cacheType(CacheType.BOTH)
                .syncLocal(true)
                .expire(Duration.ofSeconds(30))
                .build();
        criteriaCache = cacheManager.getOrCreateCache(config);
    }

    public void evict(long runnerId) {
        criteriaCache.remove(runnerId);
    }
}
