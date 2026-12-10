/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.boot.credential;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import org.febit.libci.platform.boot.config.IssuedCredentialUsageProps;
import org.febit.libci.platform.common.credential.IssuedCredentialUsageRecorder;

import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

import jakarta.annotation.PostConstruct;
import java.util.HashMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.LongAdder;

@Slf4j
@Component
public class IssuedCredentialUsageRecorderImpl implements IssuedCredentialUsageRecorder, DisposableBean {

    private static final int SHUTDOWN_AWAIT_SECONDS = 10;

    private final ConcurrentHashMap<Long, UsageCounter> counters = new ConcurrentHashMap<>();
    private final AtomicLong tracked = new AtomicLong();

    private final IssuedCredentialUsageProps props;
    private final IssuedCredentialUsageSink sink;
    private final Counter recorded;
    private final Counter dropped;
    private final Counter flushFailed;
    private final Timer flushTimer;

    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
        var thread = new Thread(r, "token-usage-flush");
        thread.setDaemon(true);
        return thread;
    });

    public IssuedCredentialUsageRecorderImpl(IssuedCredentialUsageProps props, ObjectProvider<IssuedCredentialUsageSink> sink, MeterRegistry meters) {
        this.props = props;
        this.sink = sink.getIfAvailable(() -> IssuedCredentialUsageSink.NOOP);
        this.recorded = Counter.builder("issued_credential.usage.recorded").register(meters);
        this.dropped = Counter.builder("issued_credential.usage.dropped").register(meters);
        this.flushFailed = Counter.builder("issued_credential.usage.flush.failed").register(meters);
        this.flushTimer = Timer.builder("issued_credential.usage.flush.duration").register(meters);
        meters.gauge("issued_credential.usage.tracked", counters, m -> m.size());
    }

    @PostConstruct
    void start() {
        var intervalMs = props.flushInterval().toMillis();
        scheduler.scheduleWithFixedDelay(
                this::flushQuietly,
                intervalMs,
                intervalMs,
                TimeUnit.MILLISECONDS
        );
    }

    @Override
    public void record(@Nullable Long credentialId) {
        if (credentialId == null) {
            return;
        }
        try {
            var now = System.currentTimeMillis();
            counters.compute(credentialId, (key, current) -> {
                if (current != null) {
                    current.hits.increment();
                    current.lastUsedMs.accumulateAndGet(now, Math::max);
                    recorded.increment();
                    return current;
                }
                if (tracked.getAndIncrement() >= props.maxTracked()) {
                    tracked.decrementAndGet();
                    dropped.increment();
                    return null;
                }
                var counter = new UsageCounter();
                counter.hits.increment();
                counter.lastUsedMs.set(now);
                recorded.increment();
                return counter;
            });
        } catch (RuntimeException e) {
            dropped.increment();
            log.trace("[IssuedCredential] usage record dropped on error id={}", credentialId, e);
        }
    }

    private void flushQuietly() {
        try {
            flush();
        } catch (Throwable e) {
            flushFailed.increment();
            log.warn("[IssuedCredential] usage flush aborted", e);
        }
    }

    /**
     * Remapping and removal lock the same bin, so an increment cannot be lost between remove and sum.
     */
    void flush() {
        if (counters.isEmpty()) {
            return;
        }
        var batch = HashMap.<Long, UsageStat>newHashMap(counters.size());
        for (var credentialId : counters.keySet()) {
            var counter = counters.remove(credentialId);
            if (counter == null) {
                continue;
            }
            tracked.decrementAndGet();
            var hits = counter.hits.sum();
            if (hits <= 0) {
                continue;
            }
            batch.put(credentialId, new UsageStat(hits, counter.lastUsedMs.get()));
        }
        if (batch.isEmpty()) {
            return;
        }
        flushTimer.record(() -> {
            try {
                sink.write(batch);
            } catch (RuntimeException e) {
                batch.forEach((id, stat) -> counters.compute(id, (key, current) -> {
                    var counter = current;
                    if (counter == null) {
                        tracked.incrementAndGet();
                        counter = new UsageCounter();
                    }
                    counter.hits.add(stat.hitDelta());
                    counter.lastUsedMs.accumulateAndGet(stat.lastUsedMs(), Math::max);
                    return counter;
                }));
                flushFailed.increment();
                log.warn("[IssuedCredential] usage flush failed, {} entries restored", batch.size(), e);
            }
        });
    }

    @Override
    public void destroy() {
        scheduler.shutdown();
        try {
            if (!scheduler.awaitTermination(SHUTDOWN_AWAIT_SECONDS, TimeUnit.SECONDS)) {
                scheduler.shutdownNow();
            }
        } catch (InterruptedException e) {
            scheduler.shutdownNow();
            Thread.currentThread().interrupt();
        }
        flushQuietly();
    }

    private static final class UsageCounter {
        private final LongAdder hits = new LongAdder();
        private final AtomicLong lastUsedMs = new AtomicLong();
    }
}
