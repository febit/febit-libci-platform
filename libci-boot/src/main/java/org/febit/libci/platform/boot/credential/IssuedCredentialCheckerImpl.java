/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.boot.credential;

import com.alicp.jetcache.anno.CacheInvalidate;
import com.alicp.jetcache.anno.CacheType;
import com.alicp.jetcache.anno.Cached;
import org.springframework.stereotype.Service;

import org.febit.libci.platform.boot.credential.repository.IssuedCredentialLedgerDao;
import org.febit.libci.platform.common.cache.JetCacheNames;
import org.febit.libci.platform.common.credential.IssuedCredentialChecker;

import java.time.Instant;
import java.util.concurrent.TimeUnit;

@Service
@lombok.RequiredArgsConstructor
public class IssuedCredentialCheckerImpl implements IssuedCredentialChecker {

    private final IssuedCredentialLedgerDao dao;

    @Cached(
            name = JetCacheNames.ISSUED_CREDENTIAL_ACTIVE,
            expire = 10,
            timeUnit = TimeUnit.SECONDS,
            cacheType = CacheType.BOTH,
            syncLocal = true
    )
    @Override
    public boolean isActive(Long credentialId) {
        return dao.isActive(credentialId, Instant.now());
    }

    /**
     * Name and parameter must stay aligned with {@link #isActive}, or the wrong key is evicted.
     */
    @CacheInvalidate(name = JetCacheNames.ISSUED_CREDENTIAL_ACTIVE)
    @Override
    public void invalidate(Long credentialId) {
    }
}
