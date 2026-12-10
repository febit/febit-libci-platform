/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.util;

import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

class NanosDeadlineTest {

    @Test
    void ofSetFutureDeadline() {
        var d = NanosDeadline.of(Duration.ofSeconds(10));
        assertThat(d.remaining().toMillis()).isBetween(9000L, 10000L);
    }

    @Test
    void ofZeroDeadlineAlreadyExpired() {
        var d = NanosDeadline.of(Duration.ZERO);
        assertThat(d.remaining().toNanos()).isLessThanOrEqualTo(0);
    }

    @Test
    void remainingReflectsElapsedTime() throws InterruptedException {
        var d = NanosDeadline.of(Duration.ofMillis(50));
        Thread.sleep(60);
        assertThat(d.remaining().toNanos()).isLessThan(0);
    }
}
