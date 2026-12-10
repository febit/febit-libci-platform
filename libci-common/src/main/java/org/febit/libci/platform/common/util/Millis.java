/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.util;

import lombok.experimental.UtilityClass;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

/**
 * Millisecond-precision clock: UUIDv7 ids only carry millisecond timestamps, so a created_at
 * that shares an id must be truncated to millis for the id/created_at contract to hold.
 */
@UtilityClass
public class Millis {

    public static Instant now() {
        return Instant.now().truncatedTo(ChronoUnit.MILLIS);
    }
}
