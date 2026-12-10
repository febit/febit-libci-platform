/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.component;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.springframework.stereotype.Component;

import lombok.experimental.Accessors;

import java.util.concurrent.atomic.AtomicLong;

@lombok.Getter
@Component
@Accessors(fluent = true)
public class GuardMetrics {

    private final Cleanup cleanup;
    private final Reconcile reconcile;
    private final Holdouts holdouts;
    private final Delay delay;

    public GuardMetrics(MeterRegistry registry) {
        this.cleanup = new Cleanup(registry);
        this.reconcile = new Reconcile(registry);
        this.holdouts = new Holdouts(registry);
        this.delay = new Delay(registry);
    }

    public static class Cleanup {
        private final Counter lockAcquired;
        private final Counter lockSkipped;
        private final Counter scanTotal;
        private final Counter success;
        private final Counter error;
        private final Counter deleteFail;
        private final Timer duration;

        Cleanup(MeterRegistry r) {
            this.lockAcquired = Counter.builder("guard.cleanup.lock.acquired")
                    .description("Cleanup lock acquired")
                    .register(r);
            this.lockSkipped = Counter.builder("guard.cleanup.lock.skipped")
                    .description("Cleanup lock skipped (another node holds it)")
                    .register(r);
            this.scanTotal = Counter.builder("guard.cleanup.scan.total")
                    .description("Terminal pipelines scanned per cycle")
                    .register(r);
            this.success = Counter.builder("guard.cleanup.success")
                    .description("Pipelines cleaned successfully")
                    .register(r);
            this.error = Counter.builder("guard.cleanup.error")
                    .description("Cleanup cycle/worker failures (exception during periodic scan)")
                    .register(r);
            this.deleteFail = Counter.builder("guard.cleanup.delete.fail")
                    .description("CAS batch delete failures")
                    .register(r);
            this.duration = Timer.builder("guard.cleanup.duration")
                    .description("Cleanup cycle duration")
                    .register(r);
        }

        public void lockAcquired() {
            lockAcquired.increment();
        }

        public void lockSkipped() {
            lockSkipped.increment();
        }

        public void scanTotal(long n) {
            scanTotal.increment(n);
        }

        public void success() {
            success.increment();
        }

        public void error() {
            error.increment();
        }

        public void deleteFail() {
            deleteFail.increment();
        }

        public Timer.Sample startTimer() {
            return Timer.start();
        }

        public void stopTimer(Timer.Sample sample) {
            sample.stop(duration);
        }
    }

    public static class Reconcile {
        private final Counter fail;
        private final Counter skip;

        Reconcile(MeterRegistry r) {
            this.fail = Counter.builder("guard.reconcile.fail")
                    .description("Reconciliation failures")
                    .register(r);
            this.skip = Counter.builder("guard.reconcile.skip")
                    .description("Reconciliations consistent, no patch needed")
                    .register(r);
        }

        public void fail() {
            fail.increment();
        }

        public void skip() {
            skip.increment();
        }
    }

    public static class Holdouts {
        private final Counter fallback;
        private final Counter apiSyncOk;
        private final Counter apiSyncFail;
        private final Counter skip;
        private final AtomicLong totalKeys;

        Holdouts(MeterRegistry r) {
            this.fallback = Counter.builder("guard.holdouts.fallback")
                    .description("Holdout fallback triggered")
                    .register(r);
            this.apiSyncOk = Counter.builder("guard.holdouts.api.sync.ok")
                    .description("Holdout API: sync to DB succeeded")
                    .register(r);
            this.apiSyncFail = Counter.builder("guard.holdouts.api.sync.fail")
                    .description("Holdout API: sync to DB failed")
                    .register(r);
            this.skip = Counter.builder("guard.holdouts.skip")
                    .description("Holdout syncs consistent, no patch needed")
                    .register(r);
            this.totalKeys = new AtomicLong(0);
            Gauge.builder("guard.holdouts.total_keys", totalKeys, AtomicLong::get)
                    .description("Total etcd keys under /holdouts/")
                    .register(r);
        }

        public void fallback() {
            fallback.increment();
        }

        public void skip() {
            skip.increment();
        }

        public void apiSyncOk() {
            apiSyncOk.increment();
        }

        public void apiSyncFail() {
            apiSyncFail.increment();
        }

        public void totalKeys(long n) {
            totalKeys.set(n);
        }
    }

    public static class Delay {
        private final Counter armed;
        private final Counter fired;
        private final Counter rehop;
        private final Counter deadLettered;
        private final Counter error;
        private final Counter acted;
        private final Counter noOp;
        private final Counter unknown;
        private final Counter malformed;

        Delay(MeterRegistry r) {
            this.armed = Counter.builder("guard.delay.armed")
                    .description("Stuck guard delay messages armed (scheduled in delay queue)")
                    .register(r);
            this.fired = Counter.builder("guard.delay.fired")
                    .description("Stuck guard delay messages fired (reached ready exchange)")
                    .register(r);
            this.rehop = Counter.builder("guard.delay.rehop")
                    .description("Internal rehop redeliveries (delay/activity hops)")
                    .register(r);
            this.deadLettered = Counter.builder("guard.delay.deadlettered")
                    .description("Guard delay messages dead-lettered (bad message or exceeded max rehops)")
                    .register(r);
            this.error = Counter.builder("guard.delay.error")
                    .description("Guard arming/publish failures (timer not scheduled, message dropped)")
                    .register(r);
            this.acted = Counter.builder("guard.delay.acted")
                    .description("Stuck guard actions actually performed (CAS corrected)")
                    .register(r);
            this.noOp = Counter.builder("guard.delay.noop")
                    .description("Stuck guard messages no-op (state moved before deadline)")
                    .register(r);
            this.unknown = Counter.builder("guard.delay.unknown")
                    .description("Guard messages with unknown routing key (discarded)")
                    .register(r);
            this.malformed = Counter.builder("guard.delay.malformed")
                    .description("Guard messages with empty/unparseable body (discarded)")
                    .register(r);
        }

        public void armed() {
            armed.increment();
        }

        public void fired() {
            fired.increment();
        }

        public void rehop() {
            rehop.increment();
        }

        public void deadLettered() {
            deadLettered.increment();
        }

        public void error() {
            error.increment();
        }

        public void acted() {
            acted.increment();
        }

        public void noOp() {
            noOp.increment();
        }

        public void unknown() {
            unknown.increment();
        }

        public void malformed() {
            malformed.increment();
        }
    }
}
