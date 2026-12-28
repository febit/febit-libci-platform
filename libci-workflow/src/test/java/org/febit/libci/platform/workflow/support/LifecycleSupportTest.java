/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.support;

import org.febit.common.rabbit.delay.RabbitDelayQueue;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import org.febit.libci.platform.workflow.config.LifecycleAdvanceProps;
import org.febit.libci.platform.workflow.contract.model.LifecycleErrors;
import org.febit.libci.platform.workflow.contract.model.LifecycleResult;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LifecycleSupportTest {

    private static LifecycleAdvanceProps props(int max, Duration delay) {
        return new LifecycleAdvanceProps(
                new LifecycleAdvanceProps.Retry(max, delay),
                new LifecycleAdvanceProps.Debounce(Duration.ofMillis(1), Duration.ofMillis(1), 1),
                new LifecycleAdvanceProps.DelayQueue("job"));
    }

    @Test
    void returnsSuccessImmediately() {
        var helper = new LifecycleSupport(props(3, Duration.ofMillis(1)), Mockito.mock(RabbitDelayQueue.class));
        var called = new AtomicInteger();
        var r = helper.withRetry("k", k -> {
            called.incrementAndGet();
            return LifecycleResult.ok("v");
        });
        assertTrue(r.isOk());
        assertEquals(1, called.get());
    }

    @Test
    void retriesThenSucceeds() {
        var helper = new LifecycleSupport(props(3, Duration.ofMillis(1)), Mockito.mock(RabbitDelayQueue.class));
        var called = new AtomicInteger();
        var r = helper.withRetry("k", k -> {
            called.incrementAndGet();
            return called.get() < 3
                    ? LifecycleResult.failed(LifecycleErrors.LIFECYCLE_JOB_CANCEL_INTERNAL_ERROR, "e")
                    : LifecycleResult.ok("v");
        });
        assertTrue(r.isOk());
        assertEquals(3, called.get());
    }

    @Test
    void abortsOn404WithoutRetry() {
        var helper = new LifecycleSupport(props(3, Duration.ofMillis(1)), Mockito.mock(RabbitDelayQueue.class));
        var called = new AtomicInteger();
        var r = helper.withRetry("k", k -> {
            called.incrementAndGet();
            return LifecycleResult.failed(LifecycleErrors.LIFECYCLE_JOB_NOT_FOUND, "nf");
        });
        assertTrue(r.toResponse().isFailedWithStatus(404));
        assertEquals(1, called.get());
    }

    @Test
    void exhaustsRetries() {
        var helper = new LifecycleSupport(props(3, Duration.ofMillis(1)), Mockito.mock(RabbitDelayQueue.class));
        var called = new AtomicInteger();
        var r = helper.withRetry("k", k -> {
            called.incrementAndGet();
            return LifecycleResult.failed(LifecycleErrors.LIFECYCLE_JOB_CANCEL_INTERNAL_ERROR, "e");
        });
        assertFalse(r.isOk());
        assertEquals(3, called.get());
    }

    @Test
    void interruptedBackoffStopsRetryWithInterruptFlagPreserved() {
        var helper = new LifecycleSupport(props(3, Duration.ofSeconds(30)), Mockito.mock(RabbitDelayQueue.class));
        var called = new AtomicInteger();
        Thread.currentThread().interrupt();
        try {
            var r = helper.withRetry("k", k -> {
                called.incrementAndGet();
                return LifecycleResult.failed(LifecycleErrors.LIFECYCLE_JOB_CANCEL_INTERNAL_ERROR, "e");
            });

            assertFalse(r.isOk());
            assertEquals(1, called.get());
            assertTrue(Thread.currentThread().isInterrupted());
        } finally {
            Thread.interrupted();
        }
    }
}
