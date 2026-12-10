/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.util;

import com.fasterxml.uuid.impl.TimeBasedEpochRandomGenerator;

import lombok.experimental.UtilityClass;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.UUID;

@UtilityClass
public class Uuid7 {

    private static final long TIMESTAMP_MASK = 0xFFFF_FFFF_FFFFL;

    private static final TimeBasedEpochRandomGenerator GENERATOR = new TimeBasedEpochRandomGenerator(new SecureRandom());

    public static UUID next() {
        return next(Instant.now());
    }

    public static UUID next(Instant instant) {
        return GENERATOR.construct(instant.toEpochMilli());
    }

    public static UUID min(Instant instant) {
        return min(instant.toEpochMilli());
    }

    public static UUID max(Instant instant) {
        return max(instant.toEpochMilli());
    }

    public static UUID min(long epochMilli) {
        return new UUID(
                ((epochMilli & TIMESTAMP_MASK) << 16) | 0x7000L,
                0x8000_0000_0000_0000L
        );
    }

    public static UUID max(long epochMilli) {
        return new UUID(
                ((epochMilli & TIMESTAMP_MASK) << 16) | 0x7FFFL,
                0xFFFF_FFFF_FFFF_FFFFL
        );
    }
}
