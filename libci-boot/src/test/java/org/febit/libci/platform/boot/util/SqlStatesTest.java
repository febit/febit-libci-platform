/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.boot.util;

import org.jooq.exception.DataAccessException;
import org.junit.jupiter.api.Test;
import org.postgresql.util.PSQLException;
import org.postgresql.util.PSQLState;

import java.sql.SQLException;

import static org.assertj.core.api.Assertions.assertThat;

class SqlStatesTest {

    @Test
    void detectsWrappedPostgresUniqueViolation() {
        var pg = new PSQLException("duplicate key value violates unique constraint", PSQLState.UNIQUE_VIOLATION);
        var e = new DataAccessException("duplicate key", pg);

        assertThat(SqlStates.isUniqueViolation(e)).isTrue();
    }

    @Test
    void detectsBareSqlException() {
        var e = new SQLException("duplicate key", "23505");

        assertThat(SqlStates.isUniqueViolation(e)).isTrue();
    }

    @Test
    void ignoresOtherSqlStates() {
        var e = new DataAccessException("deadlock",
                new PSQLException("deadlock detected", PSQLState.DEADLOCK_DETECTED));

        assertThat(SqlStates.isUniqueViolation(e)).isFalse();
    }

    @Test
    void ignoresNonSqlFailures() {
        assertThat(SqlStates.isUniqueViolation(new IllegalStateException("boom"))).isFalse();
    }

    @Test
    void toleratesNull() {
        assertThat(SqlStates.isUniqueViolation(null)).isFalse();
    }
}
