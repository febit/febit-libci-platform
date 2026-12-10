/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.util.h2;

import org.febit.lang.util.Lists;

import lombok.experimental.UtilityClass;
import org.jspecify.annotations.Nullable;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@UtilityClass
public class ResultReaders {

    public static List<String> readTags(ResultSet rs) throws SQLException {
        var arr = rs.getArray("tags");
        if (rs.wasNull() || arr == null) {
            return List.of();
        }
        var vals = (Object[]) arr.getArray();
        if (vals.length == 0) {
            return List.of();
        }
        return List.copyOf(Lists.collect(vals, v -> v == null ? null : v.toString()));
    }

    public static @Nullable Long readLong(ResultSet rs, String col) throws SQLException {
        long v = rs.getLong(col);
        return rs.wasNull() ? null : v;
    }

    public static @Nullable UUID readUuid(ResultSet rs, String col) throws SQLException {
        var v = rs.getString(col);
        return v == null ? null : UUID.fromString(v);
    }

    public static @Nullable Instant readInstant(ResultSet rs, String col) throws SQLException {
        var ts = rs.getTimestamp(col);
        return rs.wasNull() ? null : ts.toInstant();
    }
}
