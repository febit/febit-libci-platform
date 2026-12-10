/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.util.h2;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.sql.Array;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BindingsTest {

    private static final int IDX = 3;

    @Mock
    private PreparedStatement ps;
    @Mock
    private Connection connection;
    @Mock
    private Array sqlArray;

    @Test
    void ofLongBindsLong() throws SQLException {
        Bindings.of(5L).apply(ps, IDX);

        verify(ps).setLong(IDX, 5L);
    }

    @Test
    void ofNullableLongBindsNullWhenAbsent() throws SQLException {
        Bindings.ofNullable((Long) null).apply(ps, IDX);

        verify(ps).setNull(IDX, Types.BIGINT);
    }

    @Test
    void ofNullableLongBindsValueWhenPresent() throws SQLException {
        Bindings.ofNullable(5L).apply(ps, IDX);

        verify(ps).setLong(IDX, 5L);
    }

    @Test
    void ofIntBindsInt() throws SQLException {
        Bindings.of(7).apply(ps, IDX);

        verify(ps).setInt(IDX, 7);
    }

    @Test
    void ofBooleanBindsBoolean() throws SQLException {
        Bindings.of(true).apply(ps, IDX);

        verify(ps).setBoolean(IDX, true);
    }

    @Test
    void ofInstantBindsTimestamp() throws SQLException {
        var instant = Instant.parse("2026-01-02T03:04:05Z");

        Bindings.of(instant).apply(ps, IDX);

        verify(ps).setTimestamp(IDX, Timestamp.from(instant));
    }

    @Test
    void ofStringBindsString() throws SQLException {
        Bindings.of("value").apply(ps, IDX);

        verify(ps).setString(IDX, "value");
    }

    @Test
    void ofNullableStringBindsNullWhenAbsent() throws SQLException {
        Bindings.ofNullable((String) null).apply(ps, IDX);

        verify(ps).setNull(IDX, Types.VARCHAR);
    }

    @Test
    void ofNullableUuidBindsTextWhenPresent() throws SQLException {
        var uuid = UUID.fromString("4c3a3b5f-4444-4e5d-8c86-3f2d4b8a0d43");

        Bindings.ofNullable(uuid).apply(ps, IDX);

        verify(ps).setString(IDX, uuid.toString());
    }

    @Test
    void ofNullableUuidBindsNullWhenAbsent() throws SQLException {
        Bindings.ofNullable((UUID) null).apply(ps, IDX);

        verify(ps).setNull(IDX, Types.VARCHAR);
    }

    @Test
    void ofTagsBindsVarcharArray() throws SQLException {
        var created = new ArrayList<Object[]>();
        when(ps.getConnection()).thenReturn(connection);
        when(connection.createArrayOf(eq("VARCHAR"), any(Object[].class))).thenAnswer(invocation -> {
            created.add(invocation.getArgument(1));
            return sqlArray;
        });

        Bindings.of(List.of("linux", "docker")).apply(ps, IDX);

        assertArrayEquals(new Object[]{"linux", "docker"}, created.getFirst());
        verify(ps).setArray(IDX, sqlArray);
    }

    @Test
    void ofTagsBindsEmptyArrayWhenNoTags() throws SQLException {
        var created = new ArrayList<Object[]>();
        when(ps.getConnection()).thenReturn(connection);
        when(connection.createArrayOf(eq("VARCHAR"), any(Object[].class))).thenAnswer(invocation -> {
            created.add(invocation.getArgument(1));
            return sqlArray;
        });

        Bindings.of(List.of()).apply(ps, IDX);

        assertArrayEquals(new Object[0], created.getFirst());
    }

    @Test
    void applyAllUsesOneBasedIndexesInOrder() throws SQLException {
        Bindings.applyAll(ps, List.of(Bindings.of(1L), Bindings.of("a"), Bindings.ofNullable((String) null)));

        var order = inOrder(ps);
        verify(ps).setLong(1, 1L);
        verify(ps).setString(2, "a");
        verify(ps).setNull(3, Types.VARCHAR);
        order.verify(ps).setLong(1, 1L);
        order.verify(ps).setString(2, "a");
        order.verify(ps).setNull(3, Types.VARCHAR);
    }
}
