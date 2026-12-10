/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.util.h2;

import lombok.experimental.UtilityClass;
import org.jspecify.annotations.Nullable;

import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@UtilityClass
public class Bindings {

    public static Binding of(long value) {
        return (ps, idx) -> ps.setLong(idx, value);
    }

    public static Binding ofNullable(@Nullable Long value) {
        return value == null
                ? (ps, idx) -> ps.setNull(idx, Types.BIGINT)
                : (ps, idx) -> ps.setLong(idx, value);
    }

    public static Binding of(int value) {
        return (ps, idx) -> ps.setInt(idx, value);
    }

    public static Binding of(boolean value) {
        return (ps, idx) -> ps.setBoolean(idx, value);
    }

    public static Binding of(Instant value) {
        return (ps, idx) -> ps.setTimestamp(idx, Timestamp.from(value));
    }

    public static Binding of(String value) {
        return (ps, idx) -> ps.setString(idx, value);
    }

    public static Binding ofNullable(@Nullable String value) {
        return value == null
                ? (ps, idx) -> ps.setNull(idx, Types.VARCHAR)
                : (ps, idx) -> ps.setString(idx, value);
    }

    public static Binding ofNullable(@Nullable UUID value) {
        return value == null
                ? (ps, idx) -> ps.setNull(idx, Types.VARCHAR)
                : (ps, idx) -> ps.setString(idx, value.toString());
    }

    public static Binding of(List<String> tags) {
        return (ps, idx) -> {
            var conn = ps.getConnection();
            var arr = tags.isEmpty() ? new String[0] : tags.toArray(new String[0]);
            ps.setArray(idx, conn.createArrayOf("VARCHAR", arr));
        };
    }

    public static void applyAll(PreparedStatement ps, List<Binding> bindings) throws SQLException {
        for (int i = 0; i < bindings.size(); i++) {
            bindings.get(i).apply(ps, i + 1);
        }
    }
}
