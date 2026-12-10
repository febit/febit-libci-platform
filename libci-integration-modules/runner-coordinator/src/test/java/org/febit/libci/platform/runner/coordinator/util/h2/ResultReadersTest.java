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
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ResultReadersTest {

    private static final String COL = "tags";

    @Mock
    private ResultSet rs;
    @Mock
    private Array array;

    @Test
    void readTags_returnsEmptyWhenColumnIsNull() throws SQLException {
        when(rs.getArray(COL)).thenReturn(null);
        when(rs.wasNull()).thenReturn(true);

        assertThat(ResultReaders.readTags(rs)).isEmpty();
    }

    @Test
    void readTags_returnsEmptyForEmptyArray() throws SQLException {
        when(rs.getArray(COL)).thenReturn(array);
        when(rs.wasNull()).thenReturn(false);
        when(array.getArray()).thenReturn(new Object[0]);

        assertThat(ResultReaders.readTags(rs)).isEmpty();
    }

    @Test
    void readTags_convertsElementsToString() throws SQLException {
        when(rs.getArray(COL)).thenReturn(array);
        when(rs.wasNull()).thenReturn(false);
        when(array.getArray()).thenReturn(new Object[]{"linux", 42});

        assertThat(ResultReaders.readTags(rs))
                .containsExactly("linux", "42");
    }

    @Test
    void readLong_returnsValue() throws SQLException {
        when(rs.getLong(COL)).thenReturn(5L);
        when(rs.wasNull()).thenReturn(false);

        assertEquals(5L, ResultReaders.readLong(rs, COL));
    }

    @Test
    void readLong_returnsNullWhenSqlNull() throws SQLException {
        when(rs.getLong(COL)).thenReturn(0L);
        when(rs.wasNull()).thenReturn(true);

        assertNull(ResultReaders.readLong(rs, COL));
    }

    @Test
    void readUuid_parsesText() throws SQLException {
        var uuid = UUID.fromString("4c3a3b5f-4444-4e5d-8c86-3f2d4b8a0d43");
        when(rs.getString(COL)).thenReturn(uuid.toString());

        assertEquals(uuid, ResultReaders.readUuid(rs, COL));
    }

    @Test
    void readUuid_returnsNullWhenAbsent() throws SQLException {
        when(rs.getString(COL)).thenReturn(null);

        assertNull(ResultReaders.readUuid(rs, COL));
    }

    @Test
    void readInstant_convertsTimestamp() throws SQLException {
        var instant = Instant.parse("2026-01-02T03:04:05Z");
        when(rs.getTimestamp(COL)).thenReturn(Timestamp.from(instant));
        when(rs.wasNull()).thenReturn(false);

        assertEquals(instant, ResultReaders.readInstant(rs, COL));
    }

    @Test
    void readInstant_returnsNullWhenSqlNull() throws SQLException {
        when(rs.getTimestamp(COL)).thenReturn(null);
        when(rs.wasNull()).thenReturn(true);

        assertNull(ResultReaders.readInstant(rs, COL));
    }
}
