/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.boot.auth;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

import org.febit.libci.platform.common.auth.AccountAuthContext;
import org.febit.libci.platform.common.auth.AccountAuthLoader;
import org.febit.libci.platform.common.domain.account.AccountStatus;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AccountAuthCacheImplTest {

    @SuppressWarnings("unchecked")
    private static ObjectProvider<AccountAuthLoader> provider() {
        return mock(ObjectProvider.class);
    }

    @Test
    void loadDeniesWhenNoLoaderIsRegistered() {
        var loader = provider();
        when(loader.getIfAvailable()).thenReturn(null);

        var context = new AccountAuthCacheImpl(loader).load(42L);

        assertFalse(context.canAuthenticate());
        assertTrue(context.permissions().isEmpty());
    }

    @Test
    void loadDelegatesToTheRegisteredLoader() {
        var loader = provider();
        var expected = new AccountAuthContext(AccountStatus.ACTIVE, Set.of("ADMIN"));
        when(loader.getIfAvailable()).thenReturn(id -> expected);

        var context = new AccountAuthCacheImpl(loader).load(42L);

        assertEquals(expected, context);
    }
}
