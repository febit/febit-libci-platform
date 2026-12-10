/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.auth;

public interface AccountAuthCache {

    AccountAuthContext load(long accountId);

    /** Call after every status or permission write; skipping it leaves a stale authentication decision in cache. */
    void evict(long accountId);
}
