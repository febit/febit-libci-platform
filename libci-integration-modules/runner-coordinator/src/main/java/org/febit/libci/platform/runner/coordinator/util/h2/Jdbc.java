/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.util.h2;

import lombok.experimental.UtilityClass;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import javax.sql.DataSource;

@UtilityClass
public class Jdbc {

    @FunctionalInterface
    public interface ResultSetMapper<T> {
        T map(ResultSet rs) throws SQLException;
    }

    public static <T> T transact(DataSource dataSource, Tx<T> task) throws SQLException {
        try (var conn = dataSource.getConnection()) {
            conn.setAutoCommit(false);
            Throwable failure = null;
            try {
                var result = task.run(conn);
                conn.commit();
                return result;
            } catch (SQLException | RuntimeException | Error e) {
                failure = e;
                try {
                    conn.rollback();
                } catch (SQLException rollbackFailure) {
                    e.addSuppressed(rollbackFailure);
                }
                throw e;
            } finally {
                // Must reset autoCommit on return to the pool: the next single-statement update on this connection
                // has to commit.
                try {
                    conn.setAutoCommit(true);
                } catch (SQLException resetFailure) {
                    if (failure != null) {
                        failure.addSuppressed(resetFailure);
                    } else {
                        throw resetFailure;
                    }
                }
            }
        }
    }

    public static int update(DataSource dataSource, String sql, String ctx, Binding... binds) {
        try (var conn = dataSource.getConnection();
             var ps = conn.prepareStatement(sql)) {
            Bindings.applyAll(ps, List.of(binds));
            return ps.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to " + ctx, e);
        }
    }

    public static <T> List<T> query(DataSource dataSource, String sql, ResultSetMapper<T> mapper, Binding... binds) {
        try (var conn = dataSource.getConnection();
             var ps = conn.prepareStatement(sql)) {
            Bindings.applyAll(ps, List.of(binds));
            try (var rs = ps.executeQuery()) {
                var out = new ArrayList<T>();
                while (rs.next()) {
                    out.add(mapper.map(rs));
                }
                return out;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to query: " + sql, e);
        }
    }
}
