/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository.dao;

import org.febit.common.jooq.IDeleteDao;
import org.jooq.Configuration;
import org.springframework.stereotype.Repository;

import org.febit.libci.platform.common.jooq.BaseReadWriteDao;
import org.febit.libci.platform.jmodel.po.AccountLivenessPO;
import org.febit.libci.platform.jmodel.record.AccountLivenessRecord;
import org.febit.libci.platform.jmodel.table.TAccountLiveness;

import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.Collection;
import java.util.Map;

/**
 * Recency side-table access. Writes are update-in-place UPSERTs (HOT-friendly); this table
 * deliberately has no secondary index so writes never touch an index.
 */
@Repository
public class AccountLivenessDao
        extends BaseReadWriteDao<TAccountLiveness, AccountLivenessPO, Long, AccountLivenessRecord>
        implements IDeleteDao<TAccountLiveness, AccountLivenessPO, Long, AccountLivenessRecord> {

    public AccountLivenessDao(Configuration conf) {
        super(conf);
    }

    /** Creates or bumps the liveness row in one atomic statement. */
    public void touch(Long accountId, Instant now) {
        dsl().insertInto(T,
                        T.ACCOUNT_ID,
                        T.LAST_ACTIVE_AT,
                        T.ACTIVE_COUNT
                )
                .values(accountId, now, 1L)
                .onConflict(T.ACCOUNT_ID)
                .doUpdate()
                .set(T.LAST_ACTIVE_AT, now)
                .set(T.ACTIVE_COUNT, T.ACTIVE_COUNT.plus(1))
                .execute();
    }

    /** Records a successful login together with the liveness bump. */
    public void markLogin(Long accountId, Instant now, @Nullable String sourceIp) {
        dsl().insertInto(T,
                        T.ACCOUNT_ID,
                        T.LAST_ACTIVE_AT,
                        T.ACTIVE_COUNT,
                        T.LAST_LOGIN_AT,
                        T.LAST_LOGIN_IP
                )
                .values(accountId, now, 1L, now, sourceIp)
                .onConflict(T.ACCOUNT_ID)
                .doUpdate()
                .set(T.LAST_ACTIVE_AT, now)
                .set(T.ACTIVE_COUNT, T.ACTIVE_COUNT.plus(1))
                .set(T.LAST_LOGIN_AT, now)
                .set(T.LAST_LOGIN_IP, sourceIp)
                .execute();
    }

    /** Seeds the row at account creation without counting it as activity. */
    public void init(Long accountId, Instant now) {
        dsl().insertInto(T,
                        T.ACCOUNT_ID,
                        T.LAST_ACTIVE_AT,
                        T.ACTIVE_COUNT
                )
                .values(accountId, now, 0L)
                .onConflict(T.ACCOUNT_ID)
                .doNothing()
                .execute();
    }

    public void deleteByAccount(Long accountId) {
        deleteBy(T.ACCOUNT_ID.eq(accountId));
    }

    public void deleteByAccounts(Collection<Long> accountIds) {
        if (accountIds.isEmpty()) {
            return;
        }
        deleteBy(T.ACCOUNT_ID.in(accountIds));
    }

    public record LastLogin(@Nullable Instant lastLoginAt, @Nullable String lastLoginIp) {
    }

    @Nullable
    public LastLogin findLastLogin(Long accountId) {
        var row = dsl().select(T.LAST_LOGIN_AT, T.LAST_LOGIN_IP)
                .from(T)
                .where(T.ACCOUNT_ID.eq(accountId))
                .fetchOne();
        return row == null
                ? null
                : new LastLogin(row.get(T.LAST_LOGIN_AT), row.get(T.LAST_LOGIN_IP));
    }

    public Map<Long, Instant> findLastActiveAt(Collection<Long> accountIds) {
        if (accountIds.isEmpty()) {
            return Map.of();
        }
        return dsl().select(T.ACCOUNT_ID, T.LAST_ACTIVE_AT)
                .from(T)
                .where(T.ACCOUNT_ID.in(accountIds))
                .fetchMap(T.ACCOUNT_ID, T.LAST_ACTIVE_AT);
    }
}
