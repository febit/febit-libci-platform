/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.lifecycle;

import org.febit.lang.protocol.IResponse;
import org.junit.jupiter.api.Test;

import org.febit.libci.platform.workflow.config.LifecycleAdvanceProps;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LifecycleAdvanceHelperTest {

    private static LifecycleAdvanceProps props(int max, Duration delay) {
        return new LifecycleAdvanceProps(
                new LifecycleAdvanceProps.Retry(max, delay),
                new LifecycleAdvanceProps.Debounce(Duration.ofMillis(1), Duration.ofMillis(1), 1),
                new LifecycleAdvanceProps.DelayQueue("job"));
    }

    @Test
    void returnsSuccessImmediately() {
        var helper = new LifecycleAdvanceHelper(props(3, Duration.ofMillis(1)));
        var called = new AtomicInteger();
        var r = helper.withRetry("k", k -> {
            called.incrementAndGet();
            return IResponse.ok("v");
        });
        assertTrue(r.isSuccess());
        assertEquals(1, called.get());
    }

    @Test
    void retriesThenSucceeds() {
        var helper = new LifecycleAdvanceHelper(props(3, Duration.ofMillis(1)));
        var called = new AtomicInteger();
        var r = helper.withRetry("k", k -> {
            called.incrementAndGet();
            return called.get() < 3 ? IResponse.failed(500, "E", "e") : IResponse.ok("v");
        });
        assertTrue(r.isSuccess());
        assertEquals(3, called.get());
    }

    @Test
    void abortsOn404WithoutRetry() {
        var helper = new LifecycleAdvanceHelper(props(3, Duration.ofMillis(1)));
        var called = new AtomicInteger();
        var r = helper.withRetry("k", k -> {
            called.incrementAndGet();
            return IResponse.failed(404, "NF", "nf");
        });
        assertTrue(r.isFailedWithStatus(404));
        assertEquals(1, called.get());
    }

    @Test
    void exhaustsRetries() {
        var helper = new LifecycleAdvanceHelper(props(3, Duration.ofMillis(1)));
        var called = new AtomicInteger();
        var r = helper.withRetry("k", k -> {
            called.incrementAndGet();
            return IResponse.failed(500, "E", "e");
        });
        assertFalse(r.isSuccess());
        assertEquals(3, called.get());
    }

    @Test
    void interruptedBackoffStopsRetryWithInterruptFlagPreserved() {
        var helper = new LifecycleAdvanceHelper(props(3, Duration.ofSeconds(30)));
        var called = new AtomicInteger();
        Thread.currentThread().interrupt();
        try {
            var r = helper.withRetry("k", k -> {
                called.incrementAndGet();
                return IResponse.failed(500, "E", "e");
            });

            assertFalse(r.isSuccess());
            assertEquals(1, called.get());
            assertTrue(Thread.currentThread().isInterrupted());
        } finally {
            Thread.interrupted();
        }
    }
}
