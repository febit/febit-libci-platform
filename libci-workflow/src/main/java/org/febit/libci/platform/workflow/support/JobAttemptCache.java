/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.support;

import com.alicp.jetcache.anno.CacheType;
import com.alicp.jetcache.anno.Cached;
import org.springframework.stereotype.Service;

import org.febit.libci.platform.common.cache.JetCacheNames;
import org.febit.libci.platform.common.domain.stub.JobAttemptStub;
import org.febit.libci.platform.workflow.repository.JobAttemptRepo;

import java.util.concurrent.TimeUnit;

@Service
@lombok.RequiredArgsConstructor
public class JobAttemptCache {

    private final JobAttemptRepo repo;

    @Cached(
            name = JetCacheNames.JOB_ATTEMPT_TRAIT,
            expire = 10,
            timeUnit = TimeUnit.MINUTES,
            cacheType = CacheType.LOCAL
    )
    public JobAttemptStub stub(Long jobId, Integer iid) {
        var trait = repo.requireTraitByAttempt(jobId, iid);
        return JobAttemptStub.of(trait);
    }

}
