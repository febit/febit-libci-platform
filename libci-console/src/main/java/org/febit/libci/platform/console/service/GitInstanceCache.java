/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.service;

import com.alicp.jetcache.anno.CacheInvalidate;
import com.alicp.jetcache.anno.CacheType;
import com.alicp.jetcache.anno.Cached;
import org.apache.commons.lang3.StringUtils;
import org.febit.boot.util.Errors;
import org.springframework.stereotype.Service;

import org.febit.libci.platform.common.cache.JetCacheNames;
import org.febit.libci.platform.common.domain.git.GitInstanceBaseUrls;
import org.febit.libci.platform.console.repository.GitInstanceRepo;
import org.febit.libci.platform.jmodel.po.GitInstancePO;

import org.jspecify.annotations.Nullable;

import java.util.Objects;
import java.util.concurrent.TimeUnit;

@Service
@lombok.RequiredArgsConstructor
public class GitInstanceCache {

    private final GitInstanceRepo gitInstanceRepo;

    private static String requireUrl(@Nullable String url, String field, Long gitInstanceId) {
        Errors.BAD_REQUEST.whenFalse(
                StringUtils.isNotBlank(url),
                "Git instance {0} has no {1}", gitInstanceId, field
        );
        return Objects.requireNonNull(url);
    }

    @Cached(
            name = JetCacheNames.GIT_INSTANCE_API_BASE_URL_BY_ID,
            expire = 5,
            timeUnit = TimeUnit.MINUTES,
            cacheType = CacheType.BOTH,
            syncLocal = true
    )
    public String apiBaseUrl(Long gitInstanceId) {
        var po = gitInstanceRepo.require(gitInstanceId);
        return requireUrl(baseUrls(po).api(), "api base url", gitInstanceId);
    }

    @Cached(
            name = JetCacheNames.GIT_INSTANCE_WEB_BASE_URL_BY_ID,
            expire = 5,
            timeUnit = TimeUnit.MINUTES,
            cacheType = CacheType.BOTH,
            syncLocal = true
    )
    public String webBaseUrl(Long gitInstanceId) {
        var po = gitInstanceRepo.require(gitInstanceId);
        return requireUrl(baseUrls(po).web(), "web base url", gitInstanceId);
    }

    private static GitInstanceBaseUrls baseUrls(GitInstancePO po) {
        var urls = po.getBaseUrls();
        Errors.BAD_REQUEST.whenNull(urls, "Git instance {0} has no base urls", po.getId());
        return Objects.requireNonNull(urls);
    }

    /**
     * Names and parameters must stay aligned with {@link #apiBaseUrl} and {@link #webBaseUrl},
     * or the wrong keys are evicted.
     */
    @CacheInvalidate(name = JetCacheNames.GIT_INSTANCE_API_BASE_URL_BY_ID)
    @CacheInvalidate(name = JetCacheNames.GIT_INSTANCE_WEB_BASE_URL_BY_ID)
    public void evict(Long gitInstanceId) {
    }
}
