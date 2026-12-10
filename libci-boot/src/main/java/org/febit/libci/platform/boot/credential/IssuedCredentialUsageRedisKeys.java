/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.boot.credential;

import lombok.experimental.UtilityClass;

import java.time.Instant;

@UtilityClass
class IssuedCredentialUsageRedisKeys {

    static final String LAST_USED_KEY = "issued_credential:last_used";
    static final String HOURLY_KEY_PREFIX = "issued_credential:hourly:";
    static final long SECONDS_PER_HOUR = 3600;

    static String currentHourField() {
        return String.valueOf(Instant.now().getEpochSecond() / SECONDS_PER_HOUR);
    }
}
