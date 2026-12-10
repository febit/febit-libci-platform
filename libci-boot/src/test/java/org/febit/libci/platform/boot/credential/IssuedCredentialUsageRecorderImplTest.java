/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.boot.credential;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;

import org.febit.libci.platform.boot.config.IssuedCredentialUsageProps;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class IssuedCredentialUsageRecorderImplTest {

    @Mock
    private ObjectProvider<IssuedCredentialUsageSink> sinkProvider;
    @Mock
    private IssuedCredentialUsageSink sink;

    private final Map<Long, UsageStat> lastBatch = new HashMap<>();

    private IssuedCredentialUsageRecorderImpl recorder;

    @BeforeEach
    void setUp() {
        when(sinkProvider.getIfAvailable(any())).thenReturn(sink);
        lenient().doAnswer(invocation -> {
            Map<Long, UsageStat> batch = invocation.getArgument(0);
            lastBatch.clear();
            lastBatch.putAll(batch);
            return null;
        }).when(sink).write(any());
        recorder = new IssuedCredentialUsageRecorderImpl(
                new IssuedCredentialUsageProps(100_000, Duration.ofSeconds(30)),
                sinkProvider, new SimpleMeterRegistry()
        );
    }

    @Test
    void flushWritesAggregatedHits() {
        recorder.record(7L);
        recorder.record(7L);

        recorder.flush();

        assertThat(lastBatch).containsOnlyKeys(7L);
        assertEquals(2, lastBatch.get(7L).hitDelta());
        assertThat(lastBatch.get(7L).lastUsedMs()).isPositive();
    }

    @Test
    void secondFlushWritesNothingBecauseCountersWereRemoved() {
        recorder.record(7L);
        recorder.flush();
        recorder.flush();

        verify(sink, times(1)).write(any());
    }

    @Test
    void recordsArrivingAfterFlushStartFromAFreshCounter() {
        recorder.record(7L);
        recorder.flush();
        recorder.record(7L);
        recorder.flush();

        verify(sink, times(2)).write(any());
        assertEquals(1, lastBatch.get(7L).hitDelta());
    }

    @Test
    void nullCredentialIsIgnored() {
        recorder.record(null);
        recorder.flush();

        verifyNoInteractions(sink);
    }

    @Test
    void sinkFailureIsSwallowedAndCountersAreRestoredForRetry() {
        doThrow(new IllegalStateException("redis down")).when(sink).write(any());
        recorder.record(7L);

        assertThatCode(recorder::flush).doesNotThrowAnyException();

        recorder.flush();

        verify(sink, times(2)).write(any());
    }

    @Test
    void concurrentAdmissionsNeverExceedMaxTracked() throws InterruptedException {
        var meters = new SimpleMeterRegistry();
        var limited = new IssuedCredentialUsageRecorderImpl(
                new IssuedCredentialUsageProps(10, Duration.ofSeconds(30)), sinkProvider, meters);

        int threads = 40;
        var start = new CountDownLatch(1);
        var done = new CountDownLatch(threads);
        for (int i = 0; i < threads; i++) {
            long id = i + 1;
            new Thread(() -> {
                try {
                    start.await();
                    limited.record(id);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } finally {
                    done.countDown();
                }
            }).start();
        }
        start.countDown();
        done.await();

        limited.flush();

        assertThat(lastBatch).hasSizeLessThanOrEqualTo(10);
        assertThat(meters.find("issued_credential.usage.dropped").counter().count())
                .isGreaterThanOrEqualTo(threads - 10);
    }

    @Test
    void concurrentRecordsSurviveInterleavedFlushes() throws InterruptedException {
        var totalHits = new AtomicLong();
        lenient().doAnswer(invocation -> {
            Map<Long, UsageStat> batch = invocation.getArgument(0);
            batch.values().forEach(stat -> totalHits.addAndGet(stat.hitDelta()));
            return null;
        }).when(sink).write(any());

        int threads = 8;
        int perThread = 1000;
        var start = new CountDownLatch(1);
        var done = new CountDownLatch(threads);
        for (int i = 0; i < threads; i++) {
            new Thread(() -> {
                try {
                    start.await();
                    for (int j = 0; j < perThread; j++) {
                        recorder.record(7L);
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } finally {
                    done.countDown();
                }
            }).start();
        }
        start.countDown();
        while (done.getCount() > 0) {
            recorder.flush();
            Thread.yield();
        }
        done.await();
        recorder.flush();

        assertEquals(threads * perThread, totalHits.get());
    }
}
