/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.auth;

import org.springframework.stereotype.Component;

import org.febit.libci.platform.common.auth.AccountAuthContext;
import org.febit.libci.platform.common.auth.AccountAuthLoader;
import org.febit.libci.platform.common.domain.account.AccountStatus;
import org.febit.libci.platform.console.repository.dao.AccountDao;
import org.febit.libci.platform.console.repository.dao.AccountPermissionDao;

import java.util.Set;

@Component
@lombok.RequiredArgsConstructor
public class AccountAuthLoaderImpl implements AccountAuthLoader {

    private final AccountDao accountDao;
    private final AccountPermissionDao permissionDao;

    @Override
    public AccountAuthContext load(long accountId) {
        var account = accountDao.findValidById(accountId);
        if (account == null) {
            return new AccountAuthContext(AccountStatus.DEACTIVATED, Set.of());
        }
        return new AccountAuthContext(account.getStatus(), Set.copyOf(permissionDao.listCodesByAccount(accountId)));
    }
}
