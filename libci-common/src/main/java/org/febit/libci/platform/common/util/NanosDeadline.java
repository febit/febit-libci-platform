/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.util;

import java.time.Duration;

public record NanosDeadline(long at) {

    public static NanosDeadline of(Duration timeout) {
        return new NanosDeadline(System.nanoTime() + timeout.toNanos());
    }

    public Duration remaining() {
        return Duration.ofNanos(at - System.nanoTime());
    }
}
