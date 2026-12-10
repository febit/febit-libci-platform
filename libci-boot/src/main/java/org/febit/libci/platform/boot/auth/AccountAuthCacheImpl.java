/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.boot.auth;

import com.alicp.jetcache.anno.CacheInvalidate;
import com.alicp.jetcache.anno.CacheType;
import com.alicp.jetcache.anno.Cached;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import org.febit.libci.platform.common.auth.AccountAuthCache;
import org.febit.libci.platform.common.auth.AccountAuthContext;
import org.febit.libci.platform.common.auth.AccountAuthLoader;
import org.febit.libci.platform.common.cache.JetCacheNames;

import java.util.concurrent.TimeUnit;

@Component
@lombok.RequiredArgsConstructor
public class AccountAuthCacheImpl implements AccountAuthCache {

    private final ObjectProvider<AccountAuthLoader> loader;

    @Override
    @Cached(
            name = JetCacheNames.ACCOUNT_AUTH,
            expire = 30,
            timeUnit = TimeUnit.SECONDS,
            cacheType = CacheType.BOTH,
            syncLocal = true
    )
    public AccountAuthContext load(long accountId) {
        var delegate = loader.getIfAvailable();
        return delegate == null ? AccountAuthContext.denied() : delegate.load(accountId);
    }

    @Override
    @CacheInvalidate(name = JetCacheNames.ACCOUNT_AUTH)
    public void evict(long accountId) {
    }
}
