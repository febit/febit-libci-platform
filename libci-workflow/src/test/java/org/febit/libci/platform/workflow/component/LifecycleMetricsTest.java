/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.component;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.domain.pipeline.PipelineStatus;
import org.febit.libci.platform.workflow.lifecycle.LifecycleMetrics;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

class LifecycleMetricsTest {

    @Test
    void durationTimersRegisteredOnlyForTerminalStatuses() {
        var registry = new SimpleMeterRegistry();
        var metrics = new LifecycleMetrics(registry);

        for (var status : PipelineStatus.values()) {
            if (status.isTerminal()) {
                metrics.pipelines().time(status, Duration.ofMillis(1));
            }
        }

        var successTimer = registry.find("lifecycle.pipeline.time")
                .tag("outcome", PipelineStatus.SUCCESS.getValue())
                .timer();
        assertNotNull(successTimer);
        assertEquals(1, successTimer.count());

        var createdTimer = registry.find("lifecycle.pipeline.time")
                .tag("outcome", PipelineStatus.CREATED.getValue())
                .timer();
        assertNull(createdTimer);
    }

    @Test
    void pipelineCountersIncrement() {
        var registry = new SimpleMeterRegistry();
        var metrics = new LifecycleMetrics(registry);

        metrics.pipelines().created();
        metrics.pipelines().success();
        metrics.pipelines().failed();
        metrics.pipelines().retried();

        assertEquals(1, registry.find("lifecycle.pipeline.created").counter().count());
        assertEquals(1, registry.find("lifecycle.pipeline.success").counter().count());
        assertEquals(1, registry.find("lifecycle.pipeline.failed").counter().count());
        assertEquals(1, registry.find("lifecycle.pipeline.retry").counter().count());
    }

    @Test
    void jobAndStageCountersIncrement() {
        var registry = new SimpleMeterRegistry();
        var metrics = new LifecycleMetrics(registry);

        metrics.jobs().dispatched(2);
        metrics.jobs().claimed();
        metrics.jobs().manualRetried(3);
        metrics.stages().activated();
        metrics.stages().completed();
        metrics.stages().skipped();

        assertEquals(2, registry.find("lifecycle.job.dispatched").counter().count());
        assertEquals(1, registry.find("lifecycle.job.claimed").counter().count());
        assertEquals(3, registry.find("lifecycle.job.retry.manual").counter().count());
        assertEquals(1, registry.find("lifecycle.stage.activated").counter().count());
        assertEquals(1, registry.find("lifecycle.stage.completed").counter().count());
        assertEquals(1, registry.find("lifecycle.stage.skipped").counter().count());
    }
}
