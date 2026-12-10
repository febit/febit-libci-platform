/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.cleanup;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.ArrayBlockingQueue;

import static org.junit.jupiter.api.Assertions.assertFalse;

class PipelineCleanupCoordinatorTest {

    @Test
    void stopWorkersInterruptsBlockedWorkersWhenPoisonEnqueueIsInterrupted() throws InterruptedException {
        var queue = new ArrayBlockingQueue<PipelineCleanupCoordinator.Task>(1);
        var worker = new Thread(() -> {
            try {
                queue.take();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }, "test-cleanup-worker");
        worker.setDaemon(true);
        worker.start();

        Thread.currentThread().interrupt();
        try {
            PipelineCleanupCoordinator.stopWorkers(queue, List.of(worker));
        } finally {
            Thread.interrupted();
        }
        worker.join(1000);
        assertFalse(worker.isAlive(), "interrupted worker must exit so join cannot hang");
    }
}
