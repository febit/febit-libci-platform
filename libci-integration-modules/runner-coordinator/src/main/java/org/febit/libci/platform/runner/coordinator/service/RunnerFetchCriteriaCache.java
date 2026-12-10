/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.service;

import com.alicp.jetcache.anno.CacheInvalidate;
import com.alicp.jetcache.anno.CacheType;
import com.alicp.jetcache.anno.Cached;
import org.springframework.stereotype.Service;

import org.febit.libci.platform.common.cache.JetCacheNames;
import org.febit.libci.platform.runner.coordinator.model.fetch.RunnerFetchCriteria;
import org.febit.libci.platform.runner.coordinator.repository.RunnerRepo;

import lombok.extern.slf4j.Slf4j;

import java.util.concurrent.TimeUnit;

@Slf4j
@Service
@lombok.RequiredArgsConstructor
public class RunnerFetchCriteriaCache {

    private final RunnerRepo runnerRepo;

    @Cached(
            name = JetCacheNames.RUNNER_FETCH_CRITERIA,
            expire = 30,
            timeUnit = TimeUnit.SECONDS,
            cacheType = CacheType.BOTH,
            syncLocal = true
    )
    public RunnerFetchCriteria criteria(long runnerId) {
        var criteria = RunnerFetchCriteria.from(
                runnerRepo.require(runnerId)
        );
        log.debug("[JobReq] Runner criteria rebuilt runnerId={} scope={} locked={} projectId={} tags={}",
                runnerId, criteria.scope(), criteria.locked(), criteria.projectId(), criteria.tags());
        return criteria;
    }

    @CacheInvalidate(name = JetCacheNames.RUNNER_FETCH_CRITERIA)
    public void evict(long runnerId) {
    }
}
