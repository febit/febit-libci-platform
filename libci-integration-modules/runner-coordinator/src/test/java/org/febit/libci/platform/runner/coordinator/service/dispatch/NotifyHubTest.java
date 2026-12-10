/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.service.dispatch;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.runner.coordinator.model.fetch.JobSignal;
import org.febit.libci.platform.runner.coordinator.model.fetch.RoutingKey;

import java.time.Duration;
import java.time.Instant;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NotifyHubTest {

    private static Waiter spawnWaiter(NotifyHub hub, Set<RoutingKey> keys) {
        return spawnWaiter(hub, keys, Duration.ofSeconds(5));
    }

    private static Waiter spawnWaiter(NotifyHub hub, Set<RoutingKey> keys, Duration timeout) {
        var waiter = new Waiter();
        waiter.thread = new Thread(() -> {
            var handle = hub.register(keys, e -> true);
            try {
                waiter.result.set(hub.await(handle, timeout));
            } finally {
                hub.unregister(handle);
            }
        });
        waiter.thread.start();
        return waiter;
    }

    private static void joinAll(long millis, Waiter... waiters) throws InterruptedException {
        for (var w : waiters) {
            w.thread.join(millis);
        }
    }

    @Test
    void signalBeforeAwaitWakesWaiter() {
        var hub = new NotifyHub();
        var handle = hub.register(Set.of(RoutingKey.project(1L)), e -> true);
        try {
            int awakened = hub.signal(new JobSignal(1L, 9101L, true));
            assertEquals(1, awakened);
            assertTrue(hub.await(handle, Duration.ofSeconds(1)));
        } finally {
            hub.unregister(handle);
        }
    }

    @Test
    void signalDuringAwaitWakesWaiter() throws InterruptedException {
        var hub = new NotifyHub();
        var handle = hub.register(Set.of(RoutingKey.project(1L)), e -> true);
        var woken = new AtomicBoolean(false);
        var consumer = new Thread(() -> {
            try {
                woken.set(hub.await(handle, Duration.ofSeconds(5)));
            } finally {
                hub.unregister(handle);
            }
        });
        consumer.start();

        Thread.sleep(200);
        int awakened = hub.signal(new JobSignal(1L, 9101L, true));
        consumer.join(3000);

        assertEquals(1, awakened);
        assertThat(woken.get()).as("waiter must be woken by signal, not time out").isTrue();
    }

    @Test
    void noSignalTimesOut() throws InterruptedException {
        var hub = new NotifyHub();
        var handle = hub.register(Set.of(RoutingKey.project(2L)), e -> true);
        var woken = new AtomicBoolean(true);
        var consumer = new Thread(() -> {
            try {
                woken.set(hub.await(handle, Duration.ofMillis(150)));
            } finally {
                hub.unregister(handle);
            }
        });
        consumer.start();
        consumer.join(2000);
        assertThat(woken.get()).as("waiter must time out when no signal arrives").isFalse();
    }

    @Test
    void routesByScopeAndSystemBucketAlwaysHit() throws InterruptedException {
        var hub = new NotifyHub();
        var project1 = spawnWaiter(hub, Set.of(RoutingKey.project(1L)));
        var project2 = spawnWaiter(hub, Set.of(RoutingKey.project(2L)));
        var system = spawnWaiter(hub, Set.of(RoutingKey.system()));

        Thread.sleep(200);
        int awakened = hub.signal(new JobSignal(1L, null, true));
        joinAll(3000, project1, project2, system);

        assertThat(awakened).as("project(1) and SYSTEM buckets should be hit, project(2) not").isEqualTo(2);
        assertTrue(project1.result.get());
        assertFalse(project2.result.get());
        assertTrue(system.result.get());
    }

    @Test
    void systemBucketHitsRegardlessOfSharedEnabled() throws InterruptedException {
        // The SYSTEM bucket must wake over-approximately (never miss): shared-disabled jobs are filtered
        // by queryCandidate, not here, so waking them is required rather than a bug.
        var hub = new NotifyHub();
        var system = spawnWaiter(hub, Set.of(RoutingKey.system()), Duration.ofMillis(300));

        Thread.sleep(200);
        int notShared = hub.signal(new JobSignal(1L, null, false));
        joinAll(2000, system);
        assertThat(notShared).as("SYSTEM bucket always hit, regardless of shared_enabled").isEqualTo(1);
        assertThat(system.result.get()).as("SYSTEM handler wakes even when shared_enabled=false (SQL layer filters later)").isTrue();

        var system2 = spawnWaiter(hub, Set.of(RoutingKey.system()));
        Thread.sleep(200);
        int shared = hub.signal(new JobSignal(1L, null, true));
        joinAll(3000, system2);
        assertEquals(1, shared);
        assertThat(system2.result.get()).as("SYSTEM handler wakes when shared_enabled=true").isTrue();
    }

    @Test
    void quickMatchFalseSuppressesWake() throws InterruptedException {
        var hub = new NotifyHub();
        var handle = hub.register(Set.of(RoutingKey.project(1L)), e -> false);
        var woken = new AtomicBoolean(true);
        var consumer = new Thread(() -> {
            try {
                woken.set(hub.await(handle, Duration.ofMillis(150)));
            } finally {
                hub.unregister(handle);
            }
        });
        consumer.start();

        Thread.sleep(200);
        int awakened = hub.signal(new JobSignal(1L, 9101L, true));
        consumer.join(2000);

        assertEquals(0, awakened);
        assertThat(woken.get()).as("handler with failing quickMatch must not be woken").isFalse();
    }

    @Test
    void stopAwakensAllInFlightWaitersAndFastFailsNewRegistrations() throws InterruptedException {
        var hub = new NotifyHub();
        var inFlight = spawnWaiter(hub, Set.of(RoutingKey.project(1L)));
        var system = spawnWaiter(hub, Set.of(RoutingKey.system()), Duration.ofSeconds(5));

        Thread.sleep(200);
        hub.stop();

        joinAll(3000, inFlight, system);
        assertThat(inFlight.result.get()).as("in-flight waiter must be awakened by shutdown, not hang").isTrue();
        assertThat(system.result.get()).as("in-flight waiter must be awakened by shutdown, not hang").isTrue();
        assertThat(hub.isAccepting()).as("hub must stop accepting registrations after shutdown").isFalse();

        var late = hub.register(Set.of(RoutingKey.project(1L)), e -> true);
        assertThat(hub.await(late, Duration.ofSeconds(1))).as("registration after shutdown must be pre-awakened").isTrue();
    }

    @Test
    void signalAtAfterStopIsIgnored() {
        var hub = new NotifyHub();
        hub.stop();
        assertDoesNotThrow(() -> hub.signalAt(new JobSignal(1L, null, true), Instant.now().plusSeconds(1)));
    }

    private static final class Waiter {
        final AtomicBoolean result = new AtomicBoolean(false);
        Thread thread;
    }
}
