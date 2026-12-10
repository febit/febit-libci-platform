/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.util;

import com.fasterxml.uuid.UUIDType;
import com.fasterxml.uuid.impl.UUIDUtil;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;

class Uuid7Test {

    private static final long MS = Instant.parse("2026-02-15T00:00:00Z").toEpochMilli();

    private static long timestampOf(UUID uuid) {
        return uuid.getMostSignificantBits() >>> 16;
    }

    @Test
    void minEmbedsTimestampAndVersion() {
        var uuid = Uuid7.min(MS);
        assertThat(uuid.version()).isEqualTo(7);
        assertThat(timestampOf(uuid)).isEqualTo(MS);
    }

    @Test
    void maxEmbedsTimestampAndVersion() {
        var uuid = Uuid7.max(MS);
        assertThat(uuid.version()).isEqualTo(7);
        assertThat(timestampOf(uuid)).isEqualTo(MS);
    }

    @Test
    void minUsesZeroRandomBits() {
        var uuid = Uuid7.min(MS);
        assertThat(uuid.getMostSignificantBits() & 0xFFF).isZero();
        assertThat(uuid.getLeastSignificantBits()).isEqualTo(0x8000_0000_0000_0000L);
    }

    @Test
    void maxUsesAllRandomBits() {
        var uuid = Uuid7.max(MS);
        assertThat(uuid.getMostSignificantBits() & 0xFFF).isEqualTo(0xFFF);
        assertThat(uuid.getLeastSignificantBits()).isEqualTo(0xFFFF_FFFF_FFFF_FFFFL);
    }

    @Test
    void boundsOrderWithinAndAcrossMilliseconds() {
        assertThat(Uuid7.min(MS)).isLessThan(Uuid7.max(MS));
        assertThat(Uuid7.max(MS)).isLessThan(Uuid7.min(MS + 1));
    }

    @Test
    void instantOverloadsMatchEpochMilli() {
        var instant = Instant.parse("2026-02-15T00:00:00Z");
        assertThat(Uuid7.min(instant)).isEqualTo(Uuid7.min(instant.toEpochMilli()));
        assertThat(Uuid7.max(instant)).isEqualTo(Uuid7.max(instant.toEpochMilli()));
    }

    @Test
    void timestampMaskedTo48Bits() {
        var overflow = (1L << 48) + MS;
        assertThat(timestampOf(Uuid7.min(overflow))).isEqualTo(MS);
        assertThat(timestampOf(Uuid7.max(overflow))).isEqualTo(MS);
    }

    @Test
    void timestampExtractableByFasterxmlUuid() {
        assertEquals(MS, UUIDUtil.extractTimestamp(Uuid7.min(MS)));
        assertEquals(MS, UUIDUtil.extractTimestamp(Uuid7.max(MS)));
    }

    @Test
    void typeOfRecognizesEpoch() {
        assertEquals(UUIDType.TIME_BASED_EPOCH, UUIDUtil.typeOf(Uuid7.min(MS)));
        assertEquals(UUIDType.TIME_BASED_EPOCH, UUIDUtil.typeOf(Uuid7.max(MS)));
    }
}
