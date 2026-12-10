/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.service.dispatch;

import org.springframework.scheduling.TaskScheduler;
import org.springframework.stereotype.Component;

import org.febit.libci.platform.runner.coordinator.config.JobFetchProps;
import org.febit.libci.platform.runner.coordinator.repository.RunnerRepo;

import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ScheduledFuture;

@Slf4j
@Component
@lombok.RequiredArgsConstructor
public class DispatchStatsReporter {

    private final TaskScheduler taskScheduler;
    private final ScheduledJobQueue queue;
    private final RunnerRepo runnerRepo;
    private final JobFetchProps props;

    @Nullable
    private ScheduledFuture<?> scheduled;

    static String humanize(Duration d) {
        var seconds = Math.max(0, d.toSeconds());
        if (seconds < 60) {
            return seconds + "s";
        }
        var hours = seconds / 3600;
        var minutes = (seconds % 3600) / 60;
        if (hours > 0) {
            return minutes > 0 ? hours + "h" + minutes + "m" : hours + "h";
        }
        return minutes + "m";
    }

    @PostConstruct
    void init() {
        this.scheduled = taskScheduler.scheduleWithFixedDelay(this::report, props.statsInterval());
        log.info("[Dispatch] Stats reporter scheduled interval={}", props.statsInterval());
    }

    @PreDestroy
    void destroy() {
        if (scheduled != null) {
            scheduled.cancel(false);
        }
    }

    private void report() {
        try {
            doReport();
        } catch (Throwable e) {
            log.error("[Dispatch] Stats report failed", e);
        }
    }

    private void doReport() {
        var now = Instant.now();
        var stuckAfter = props.statsStuckAfter();

        var stats = queue.statsOf(now);
        var totalRunners = runnerRepo.countAll();
        var enabledRunners = runnerRepo.countByEnabled(true);
        var freshWindow = humanize(ScheduledJobQueue.STATS_FRESH_WINDOW);
        var midWindow = humanize(ScheduledJobQueue.STATS_MID_WINDOW);
        log.info(
                "[Dispatch] Stats queue={} (<{}={}, {}-{}={}, >{}={}, cooldown={}), "
                        + "runners={} (enabled={}, disabled={})",
                stats.total(),
                freshWindow, stats.freshCount(),
                freshWindow, midWindow, stats.midCount(),
                midWindow, stats.oldCount(),
                stats.cooldownCount(),
                totalRunners, enabledRunners, totalRunners - enabledRunners
        );

        var stuck = queue.listStuck(now.minus(stuckAfter), props.statsLimit());
        if (!stuck.isEmpty()) {
            log.warn(
                    "[Dispatch] Stuck {} job(s) waiting > {} (oldest first): {}",
                    stuck.size(), humanize(stuckAfter), stuck
            );
        }
    }
}
