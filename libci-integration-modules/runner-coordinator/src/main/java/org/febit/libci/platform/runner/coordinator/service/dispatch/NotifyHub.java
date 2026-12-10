/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.service.dispatch;

import org.springframework.context.SmartLifecycle;
import org.springframework.stereotype.Component;

import org.febit.libci.platform.common.app.AppLifecyclePhases;
import org.febit.libci.platform.common.util.MdcScope;
import org.febit.libci.platform.runner.coordinator.model.fetch.JobSignal;
import org.febit.libci.platform.runner.coordinator.model.fetch.RoutingKey;

import lombok.extern.slf4j.Slf4j;

import java.time.Duration;
import java.time.Instant;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Predicate;

@Slf4j
@Component
public class NotifyHub implements SmartLifecycle {

    private static final long SIGNAL_AT_SAFE_MARGIN_MS = 5;
    private static final long NANOS_PER_MILLI = 1_000_000;

    private final ReentrantLock lock = new ReentrantLock();
    private final Map<RoutingKey, Set<WaitStub>> buckets = new ConcurrentHashMap<>();
    private final ScheduledExecutorService scheduler
            = Executors.newSingleThreadScheduledExecutor(signalThreadFactory());

    private final AtomicBoolean accepting = new AtomicBoolean(true);

    private static ThreadFactory signalThreadFactory() {
        return Thread.ofPlatform().name("notify-hub-signal").daemon().factory();
    }

    private static Set<RoutingKey> routingKeysOf(JobSignal event) {
        var keys = HashSet.<RoutingKey>newHashSet(3);
        if (event.projectId() != null) {
            keys.add(RoutingKey.project(event.projectId()));
        }
        if (event.gitRepoId() != null) {
            keys.add(RoutingKey.repo(event.gitRepoId()));
        }
        // SYSTEM always matches: over-waking is safe (never miss), the query layer filters the rest.
        keys.add(RoutingKey.system());
        return keys;
    }

    @Override
    public void start() {
    }

    @Override
    public void stop() {
        accepting.set(false);
        lock.lock();
        try {
            int awakened = 0;
            for (var handlers : buckets.values()) {
                for (var h : handlers) {
                    if (h.wakePending) {
                        continue;
                    }
                    h.wakePending = true;
                    h.condition.signalAll();
                    awakened++;
                }
            }
            if (awakened > 0) {
                log.info("[NotifyHub] Graceful shutdown: awakened {} waiter(s)", awakened);
            }
            buckets.clear();
        } finally {
            lock.unlock();
        }
        scheduler.shutdownNow();
    }

    @Override
    public boolean isRunning() {
        return accepting.get();
    }

    @Override
    public int getPhase() {
        return AppLifecyclePhases.REALTIME_SHUTDOWN;
    }

    public boolean isAccepting() {
        return accepting.get();
    }

    public WaitStub register(Set<RoutingKey> routingKeys, Predicate<JobSignal> quickMatch) {
        var stub = new WaitStub(
                lock.newCondition(),
                Set.copyOf(routingKeys),
                quickMatch
        );
        lock.lock();
        try {
            if (!accepting.get()) {
                stub.wakePending = true;
                log.debug("[NotifyHub] Waiter released: hub not accepting keys={}", stub.routingKeys());
                return stub;
            }
            for (var key : stub.routingKeys()) {
                var bucket = buckets.computeIfAbsent(key, _ -> ConcurrentHashMap.newKeySet());
                bucket.add(stub);
            }
            return stub;
        } finally {
            lock.unlock();
        }
    }

    public void unregister(WaitStub stub) {
        lock.lock();
        try {
            for (var key : stub.routingKeys()) {
                var set = buckets.get(key);
                if (set == null) {
                    continue;
                }
                set.remove(stub);
                if (set.isEmpty()) {
                    buckets.remove(key, set);
                }
            }
        } finally {
            lock.unlock();
        }
    }

    public int signal(JobSignal event) {
        var targetKeys = routingKeysOf(event);
        lock.lock();
        try {
            int awakened = 0;
            for (var key : targetKeys) {
                var handlers = buckets.get(key);
                if (handlers == null) {
                    continue;
                }
                for (var h : handlers) {
                    if (h.wakePending) {
                        continue;
                    }
                    if (h.quickMatch().test(event)) {
                        h.wakePending = true;
                        h.condition.signalAll();
                        awakened++;
                    }
                }
            }
            if (awakened > 0) {
                log.debug(
                        "[NotifyHub] Signal projectId={} gitRepoId={} sharedEnabled={} keys={} awakened={}",
                        event.projectId(), event.gitRepoId(), event.sharedEnabled(), targetKeys.size(), awakened
                );
            }
            return awakened;
        } finally {
            lock.unlock();
        }
    }

    public void signalAt(JobSignal event, Instant at) {
        if (scheduler.isShutdown()) {
            return;
        }
        var deltaNanos = Duration.between(Instant.now(), at).toNanos();
        var delayMs = Math.max(0, (deltaNanos + NANOS_PER_MILLI - 1) / NANOS_PER_MILLI + SIGNAL_AT_SAFE_MARGIN_MS);
        scheduler.schedule(MdcScope.wrap(() -> {
            try {
                signal(event);
            } catch (Throwable e) {
                log.error("[NotifyHub] Scheduled signal failed event={}", event, e);
            }
        }), delayMs, TimeUnit.MILLISECONDS);
    }

    public boolean await(WaitStub stub, Duration timeout) {
        lock.lock();
        try {
            if (stub.wakePending) {
                stub.wakePending = false;
                return true;
            }
            long nanos = timeout.toNanos();
            while (!stub.wakePending && nanos > 0) {
                nanos = stub.condition.awaitNanos(nanos);
            }
            boolean woken = stub.wakePending;
            stub.wakePending = false;
            if (!woken) {
                log.debug("[NotifyHub] Waiter await timed out timeout={} keys={}", timeout, stub.routingKeys());
            }
            return woken;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            stub.wakePending = false;
            return false;
        } finally {
            lock.unlock();
        }
    }
}
