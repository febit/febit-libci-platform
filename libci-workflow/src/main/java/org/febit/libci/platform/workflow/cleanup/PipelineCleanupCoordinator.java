/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.cleanup;

import io.etcd.jetcd.Client;
import org.febit.common.etcd.locks.EtcdLock;
import org.febit.common.etcd.locks.EtcdLockRegistry;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.stereotype.Component;

import org.febit.libci.platform.common.annotation.VisibleForTesting;
import org.febit.libci.platform.workflow.component.GuardMetrics;
import org.febit.libci.platform.workflow.config.guard.GuardCleanupProps;
import org.febit.libci.platform.workflow.config.guard.GuardDelayProps;
import org.febit.libci.platform.workflow.model.state.PipelineStateRecord;
import org.febit.libci.platform.workflow.store.HoldoutStore;
import org.febit.libci.platform.workflow.support.CleanupDecisions;

import lombok.extern.slf4j.Slf4j;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ScheduledFuture;

@Slf4j
@Component
@lombok.RequiredArgsConstructor
public class PipelineCleanupCoordinator {

    private static final String LOCK_KEY = "/locks/cleanup/pipelines";

    private final Client etcdClient;
    private final CleanupEtcdSupport cleanupEtcdSupport;
    private final PipelineCleanupService cleanupService;
    private final GuardMetrics metrics;
    private final GuardCleanupProps props;
    private final HoldoutStore holdoutStore;
    private final GuardDelayProps delayProps;

    private final TaskScheduler taskScheduler;
    private ScheduledFuture<?> scheduledCleanup;

    private EtcdLockRegistry registry;

    @PostConstruct
    void init() {
        this.registry = EtcdLockRegistry.create(etcdClient);
        this.scheduledCleanup = taskScheduler.scheduleWithFixedDelay(this::periodic, props.interval());
    }

    @PreDestroy
    void destroy() {
        if (scheduledCleanup != null) {
            scheduledCleanup.cancel(false);
        }
        if (registry != null) {
            registry.close();
        }
    }

    private void periodic() {
        // Any throwable escaping a fixed-delay task cancels all future runs, so keep the whole body guarded.
        try {
            var lock = registry.lockFor(LOCK_KEY);
            if (!tryAcquire(lock)) {
                metrics.cleanup().lockSkipped();
                return;
            }
            var sample = metrics.cleanup().startTimer();
            try {
                scanAndCleanup();
            } catch (Exception e) {
                log.error("[Cleanup] Periodic cleanup failed", e);
                metrics.cleanup().error();
            } finally {
                metrics.cleanup().stopTimer(sample);
                lock.close();
            }
        } catch (Throwable e) {
            log.error("[Cleanup] Periodic cleanup failed outside scan", e);
            metrics.cleanup().error();
        }
    }

    private boolean holdExpired(PipelineStateRecord state, Instant now) {
        return CleanupDecisions.isHoldExpired(state.value().completedAt(), now, delayProps.cleanupHoldFor(state.status()));
    }

    private boolean tryAcquire(EtcdLock lock) {
        try {
            if (lock.tryLock(props.tryLockTimeout())) {
                metrics.cleanup().lockAcquired();
                return true;
            }
            log.debug("[Cleanup] Cleanup lock not acquired, another node cleaning");
            return false;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.warn("[Cleanup] Cleanup lock acquire interrupted", e);
            return false;
        }
    }

    private void scanAndCleanup() {
        var queue = new ArrayBlockingQueue<Task>(props.queueCapacity());
        var workers = startWorkers(props.workers(), queue);
        var now = Instant.now();
        long scanned = 0;
        try (var stream = cleanupEtcdSupport.pipelines(props.pageSize())) {
            for (var it = stream.iterator(); it.hasNext(); ) {
                var state = it.next();
                if (!state.isTerminal()) {
                    continue;
                }
                // Only sweep entries whose hold expired: early cleanup would break the hold window.
                if (!holdExpired(state, now)) {
                    continue;
                }
                try {
                    queue.put(new Task(state));
                    scanned++;
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        } finally {
            stopWorkers(queue, workers);
        }
        metrics.cleanup().scanTotal(scanned);
        var holdouts = holdoutStore.totalKeys();
        metrics.holdouts().totalKeys(holdouts);
        log.info("[Cleanup] Periodic scan done scanned={} holdouts={}", scanned, holdouts);
    }

    private List<Thread> startWorkers(int n, BlockingQueue<Task> queue) {
        var workers = new ArrayList<Thread>(n);
        for (int i = 0; i < n; i++) {
            var worker = new Thread(() -> runWorker(queue), "cleanup-worker-" + i);
            worker.start();
            workers.add(worker);
        }
        return workers;
    }

    @VisibleForTesting
    static void stopWorkers(BlockingQueue<Task> queue, List<Thread> workers) {
        var poisonSkipped = false;
        for (int i = 0; i < workers.size(); i++) {
            try {
                queue.put(Task.POISON);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                log.debug("[Cleanup] Interrupted while stopping cleanup workers", e);
                poisonSkipped = true;
                break;
            }
        }
        if (poisonSkipped) {
            for (var worker : workers) {
                worker.interrupt();
            }
        }
        for (var worker : workers) {
            try {
                worker.join();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                log.debug("[Cleanup] Interrupted while joining cleanup worker", e);
                for (var pending : workers) {
                    pending.interrupt();
                }
                break;
            }
        }
    }

    private void runWorker(BlockingQueue<Task> queue) {
        while (true) {
            Task task;
            try {
                task = queue.take();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
            if (task == Task.POISON) {
                break;
            }
            cleanupTask(task);
        }
    }

    private void cleanupTask(Task task) {
        try {
            cleanupService.cleanup(task.state().key(), task.state());
        } catch (Exception e) {
            log.error("[Cleanup] Cleanup failed for pipe={}", task.state().key(), e);
            metrics.cleanup().error();
        }
    }

    record Task(PipelineStateRecord state) {
        static final Task POISON = new Task(null);
    }
}
