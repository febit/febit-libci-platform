/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.auth;

import org.febit.libci.platform.common.domain.account.AccountStatus;

import java.util.Set;

public record AccountAuthContext(
        AccountStatus status,
        Set<String> permissions
) {

    public AccountAuthContext {
        permissions = Set.copyOf(permissions);
    }

    public boolean canAuthenticate() {
        return status.canAuthenticate();
    }

    public static AccountAuthContext denied() {
        return new AccountAuthContext(AccountStatus.DEACTIVATED, Set.of());
    }
}
