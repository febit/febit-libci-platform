/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.support;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class CleanupDecisionsTest {

    private static final Instant COMPLETED = Instant.parse("2026-11-11T00:00:00Z");

    @Test
    void nullCompletionNeverExpires() {
        var now = Instant.parse("2026-11-11T01:00:00Z");
        assertThat(CleanupDecisions.isHoldExpired(null, now, Duration.ofMinutes(30))).isFalse();
    }

    @Test
    void exactlyAtHoldBoundaryExpires() {
        var hold = Duration.ofMinutes(30);
        var now = COMPLETED.plus(hold);
        assertThat(CleanupDecisions.isHoldExpired(COMPLETED, now, hold)).isTrue();
    }

    @Test
    void justBeforeHoldBoundaryNotExpired() {
        var hold = Duration.ofMinutes(30);
        var now = COMPLETED.plus(hold).minusMillis(1);
        assertThat(CleanupDecisions.isHoldExpired(COMPLETED, now, hold)).isFalse();
    }

    @Test
    void wellPastHoldExpires() {
        var hold = Duration.ofMinutes(30);
        var now = COMPLETED.plus(Duration.ofHours(2));
        assertThat(CleanupDecisions.isHoldExpired(COMPLETED, now, hold)).isTrue();
    }

    @Test
    void futureCompletionNotExpired() {
        var hold = Duration.ofMinutes(30);
        var now = COMPLETED.minus(Duration.ofMinutes(1));
        assertThat(CleanupDecisions.isHoldExpired(COMPLETED, now, hold)).isFalse();
    }
}
