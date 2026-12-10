/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.repository.dao;

import org.jooq.Configuration;
import org.junit.jupiter.api.Test;

import org.febit.libci.platform.jmodel.table.TAccountLiveness;
import org.febit.libci.platform.test.db.RealPostgresTest;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

@RealPostgresTest
class AccountLivenessDaoTest {

    private static final long ACCOUNT = 9101L;
    private static final TAccountLiveness L = new TAccountLiveness();

    private static long activeCount(Configuration conf, long accountId) {
        return conf.dsl().select(L.ACTIVE_COUNT)
                .from(L)
                .where(L.ACCOUNT_ID.eq(accountId))
                .fetchOne(0, Long.class);
    }

    @Test
    void initSeedsActiveAtWithoutLoginEvidence(AccountLivenessDao dao, Configuration conf) {
        var first = Instant.parse("2026-01-01T00:00:00Z");

        dao.init(ACCOUNT, first);
        dao.init(ACCOUNT, first.plusSeconds(60));

        assertEquals(Map.of(ACCOUNT, first), dao.findLastActiveAt(List.of(ACCOUNT)));
        assertEquals(0L, activeCount(conf, ACCOUNT));
        var login = dao.findLastLogin(ACCOUNT);
        assertNotNull(login);
        assertNull(login.lastLoginAt());
        assertNull(login.lastLoginIp());
    }

    @Test
    void touchBumpsActiveCountWithoutOverwritingLoginEvidence(AccountLivenessDao dao, Configuration conf) {
        var first = Instant.parse("2026-01-01T00:00:00Z");
        dao.markLogin(ACCOUNT, first, "203.0.113.7");

        dao.touch(ACCOUNT, first.plusSeconds(60));

        assertEquals(first.plusSeconds(60), dao.findLastActiveAt(List.of(ACCOUNT)).get(ACCOUNT));
        assertEquals(2L, activeCount(conf, ACCOUNT));
        var login = dao.findLastLogin(ACCOUNT);
        assertEquals(first, login.lastLoginAt());
        assertEquals("203.0.113.7", login.lastLoginIp());
    }

    @Test
    void markLoginOverwritesThePreviousLoginEvidence(AccountLivenessDao dao, Configuration conf) {
        var first = Instant.parse("2026-01-01T00:00:00Z");
        var second = first.plusSeconds(3600);

        dao.markLogin(ACCOUNT, first, "203.0.113.7");
        dao.markLogin(ACCOUNT, second, "198.51.100.9");

        var login = dao.findLastLogin(ACCOUNT);
        assertEquals(second, login.lastLoginAt());
        assertEquals("198.51.100.9", login.lastLoginIp());
        assertEquals(2L, activeCount(conf, ACCOUNT));
    }

    @Test
    void deleteByAccountClearsTheEvidenceOnlyForThatAccount(AccountLivenessDao dao) {
        var at = Instant.parse("2026-01-01T00:00:00Z");
        dao.markLogin(ACCOUNT, at, "203.0.113.7");
        dao.markLogin(ACCOUNT + 1, at, "198.51.100.9");

        dao.deleteByAccount(ACCOUNT);

        assertNull(dao.findLastLogin(ACCOUNT));
        assertThat(dao.findLastActiveAt(List.of(ACCOUNT))).isEmpty();
        assertNotNull(dao.findLastLogin(ACCOUNT + 1));
    }
}
