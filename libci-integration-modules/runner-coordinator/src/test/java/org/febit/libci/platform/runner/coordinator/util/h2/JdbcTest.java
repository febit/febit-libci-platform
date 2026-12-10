/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.util.h2;

import org.h2.jdbcx.JdbcConnectionPool;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.UUID;
import javax.sql.DataSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * H2's {@link JdbcConnectionPool} is not a managed pool: it hands the same physical session back without resetting
 * session state. A transaction that leaves {@code autoCommit} off would make every later single-statement write on
 * that connection uncommitted and silently rolled back when the connection returns to the pool.
 */
class JdbcTest {

    private JdbcConnectionPool pool;

    @BeforeEach
    void setUp() throws SQLException {
        pool = JdbcConnectionPool.create(
                "jdbc:h2:mem:jdbc-" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1",
                "sa", ""
        );
        try (var conn = pool.getConnection(); var st = conn.createStatement()) {
            st.execute("CREATE TABLE t (id INT PRIMARY KEY)");
        }
    }

    @AfterEach
    void tearDown() {
        pool.dispose();
    }

    @Test
    void transactRestoresAutoCommitOnThePooledConnection() throws SQLException {
        Jdbc.transact(pool, conn -> null);

        try (var conn = pool.getConnection()) {
            assertTrue(conn.getAutoCommit());
        }
    }

    @Test
    void aWriteAfterTransactIsCommitted() throws SQLException {
        Jdbc.transact(pool, conn -> null);

        Jdbc.update(pool, "INSERT INTO t (id) VALUES (?)", "insert row", Bindings.of(1));

        var rows = Jdbc.query(pool, "SELECT id FROM t", rs -> rs.getInt("id"));
        assertEquals(1, rows.size());
        assertEquals(1, rows.getFirst());
    }

    @Test
    void transactRollsBackAndStillRestoresAutoCommit() throws SQLException {
        try {
            Jdbc.transact(pool, conn -> {
                try (var ps = conn.prepareStatement("INSERT INTO t (id) VALUES (?)")) {
                    ps.setInt(1, 2);
                    ps.executeUpdate();
                }
                throw new SQLException("simulated failure");
            });
        } catch (SQLException _) {
        }

        assertTrue(Jdbc.query(pool, "SELECT id FROM t", rs -> rs.getInt("id")).isEmpty());
        try (var conn = pool.getConnection()) {
            assertTrue(conn.getAutoCommit());
        }
    }

    @Test
    void cleanupFailureDoesNotMaskTheOriginalException() throws SQLException {
        var connection = mock(Connection.class);
        doThrow(new SQLException("reset failed")).when(connection).setAutoCommit(true);
        var dataSource = mock(DataSource.class);
        when(dataSource.getConnection()).thenReturn(connection);

        var thrown = assertThrows(SQLException.class, () ->
                Jdbc.transact(dataSource, conn -> {
                    throw new SQLException("original failure");
                }));

        assertEquals("original failure", thrown.getMessage());
        assertEquals(1, thrown.getSuppressed().length);
        assertEquals("reset failed", thrown.getSuppressed()[0].getMessage());
    }
}
