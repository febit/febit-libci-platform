/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.service.dispatch;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.scheduling.TaskScheduler;
import org.tabletest.junit.TableTest;

import org.febit.libci.platform.runner.coordinator.config.JobFetchProps;
import org.febit.libci.platform.runner.coordinator.repository.RunnerRepo;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.ScheduledFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DispatchStatsReporterTest {

    @Mock
    private TaskScheduler scheduler;
    @Mock
    private ScheduledJobQueue queue;
    @Mock
    private RunnerRepo runnerRepo;
    @Mock
    private JobFetchProps props;

    @InjectMocks
    private DispatchStatsReporter reporter;

    @TableTest("""
            Scenario       | seconds | expectHumanized
            zero           | 0       | 0s
            negative       | -5      | 0s
            under a minute | 59      | 59s
            exactly minute | 60      | 1m
            minutes only   | 3599    | 59m
            exactly hour   | 3600    | 1h
            hour and min   | 3660    | 1h1m
            two hours      | 7200    | 2h
            """)
    void humanizesDuration(String seconds, String expectHumanized) {
        assertThat(DispatchStatsReporter.humanize(Duration.ofSeconds(Long.parseLong(seconds))))
                .as("seconds=%s", seconds)
                .isEqualTo(expectHumanized);
    }

    @Test
    void destroyWithoutInitIsNoOp() {
        assertDoesNotThrow(reporter::destroy);
    }

    @Test
    void initSchedulesTheReportAndDestroyCancelsIt() {
        ScheduledFuture<?> future = mock(ScheduledFuture.class);
        var interval = Duration.ofSeconds(30);
        when(props.statsInterval()).thenReturn(interval);
        doReturn(future).when(scheduler).scheduleWithFixedDelay(any(Runnable.class), eq(interval));

        reporter.init();
        reporter.destroy();

        verify(scheduler).scheduleWithFixedDelay(any(Runnable.class), eq(interval));
        verify(future).cancel(false);
    }

    @Test
    void reportSwallowsQueueFailures() {
        var report = captureScheduledReport();
        when(queue.statsOf(any())).thenThrow(new IllegalStateException("boom"));

        assertDoesNotThrow(report::run);
    }

    @Test
    void reportsQueueAndRunnerStats() {
        var report = captureScheduledReport();
        when(props.statsStuckAfter()).thenReturn(Duration.ofMinutes(10));
        when(props.statsLimit()).thenReturn(5);
        when(queue.statsOf(any())).thenReturn(new ScheduledJobQueue.QueueStats(3, 1, 1, 1, 0));
        when(queue.listStuck(any(), eq(5))).thenReturn(List.of());
        when(runnerRepo.countAll()).thenReturn(7);
        when(runnerRepo.countByEnabled(true)).thenReturn(4);

        assertDoesNotThrow(report::run);

        verify(queue).listStuck(any(), eq(5));
        verify(runnerRepo).countByEnabled(true);
    }

    @Test
    void warnsAboutStuckJobs() {
        var report = captureScheduledReport();
        when(props.statsStuckAfter()).thenReturn(Duration.ofMinutes(10));
        when(props.statsLimit()).thenReturn(5);
        when(queue.statsOf(any())).thenReturn(new ScheduledJobQueue.QueueStats(1, 0, 0, 1, 0));
        when(queue.listStuck(any(), eq(5))).thenReturn(List.of(new ScheduledJobQueue.StuckJob(
                1L, 1, 100L, 1, 1, List.of("a"), true, true, Instant.parse("2026-01-01T00:00:00Z"))));
        when(runnerRepo.countAll()).thenReturn(0);
        when(runnerRepo.countByEnabled(true)).thenReturn(0);

        assertDoesNotThrow(report::run);

        verify(queue).listStuck(any(), eq(5));
    }

    private Runnable captureScheduledReport() {
        var captor = ArgumentCaptor.forClass(Runnable.class);
        var interval = Duration.ofSeconds(30);
        when(props.statsInterval()).thenReturn(interval);
        reporter.init();
        verify(scheduler).scheduleWithFixedDelay(captor.capture(), eq(interval));
        return captor.getValue();
    }
}
