/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository.dao;

import org.febit.common.jooq.BaseCrudDao;
import org.jooq.Configuration;
import org.springframework.stereotype.Repository;

import org.febit.libci.platform.common.auth.PermissionCodes;
import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.jmodel.po.AccountPermissionPO;
import org.febit.libci.platform.jmodel.record.AccountPermissionRecord;
import org.febit.libci.platform.jmodel.table.TAccountPermission;

import java.util.Collection;
import java.util.List;

@Repository
public class AccountPermissionDao
        extends BaseCrudDao<TAccountPermission, AccountPermissionPO, Long, AccountPermissionRecord> {

    public AccountPermissionDao(Configuration conf) {
        super(conf);
    }

    public boolean hasAnyPermission(Long accountId, Collection<String> permissions) {
        if (permissions.isEmpty()) {
            return false;
        }
        return existsBy(
                T.ACCOUNT_ID.eq(accountId),
                T.CODE.in(permissions)
        );
    }

    public boolean hasAdminOtherThan(Long accountId) {
        return existsBy(
                T.CODE.eq(PermissionCodes.ADMIN),
                T.ACCOUNT_ID.ne(accountId)
        );
    }

    public List<String> listCodesByAccount(Long accountId) {
        return dsl().select(T.CODE)
                .from(T)
                .where(T.ACCOUNT_ID.eq(accountId))
                .fetch(T.CODE);
    }

    public void relate(Long accountId, Collection<String> permissions, AppAuth auth) {
        if (permissions.isEmpty()) {
            return;
        }
        var createdBy = auth.identifier();
        var insertDsl = insert()
                .columns(T.ACCOUNT_ID, T.CODE, T.CREATED_BY, T.UPDATED_BY);
        for (var code : permissions) {
            insertDsl = insertDsl.values(accountId, code, createdBy, createdBy);
        }
        insertDsl.onDuplicateKeyIgnore()
                .execute();
    }

    public void unrelate(Long accountId, Collection<String> permissions) {
        if (permissions.isEmpty()) {
            return;
        }
        deleteBy(
                T.ACCOUNT_ID.eq(accountId),
                T.CODE.in(permissions)
        );
    }

    private void unrelateByAccount(Long accountId) {
        deleteBy(
                T.ACCOUNT_ID.eq(accountId)
        );
    }

    private void unrelateExcludeRoles(Long accountId, Collection<String> permissions) {
        if (permissions.isEmpty()) {
            unrelateByAccount(accountId);
            return;
        }
        deleteBy(
                T.ACCOUNT_ID.eq(accountId),
                T.CODE.notIn(permissions)
        );
    }

    public void fullRelate(Long accountId, Collection<String> permissions, AppAuth auth) {
        relate(accountId, permissions, auth);
        unrelateExcludeRoles(accountId, permissions);
    }

}
