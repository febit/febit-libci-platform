/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.config;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Binding;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ScheduledJobCdcConfigTest {

    private static final String BASE = "workflow.cdc.v1";

    @Test
    void queueIsExclusiveNonDurableAutoDelete() {
        var config = new ScheduledJobCdcConfig(new CdcRabbitProps(BASE, BASE));
        var queue = config.scheduledJobCdcQueue();

        // RabbitMQ 4 rejects non-exclusive transient queues (transient_nonexcl_queues).
        assertTrue(queue.isExclusive(), "per-instance queue must be exclusive");
        assertTrue(queue.isAutoDelete());
        assertFalse(queue.isDurable());
        assertTrue(queue.getName().startsWith(BASE + ".scheduled."), queue.getName());
    }

    @Test
    void topologyBindsQueueToJobFanout() {
        var config = new ScheduledJobCdcConfig(new CdcRabbitProps(BASE, BASE));
        var queue = config.scheduledJobCdcQueue();
        var declarables = config.scheduledJobCdcTopology(queue);

        var bindings = declarables.getDeclarablesByType(Binding.class);
        assertTrue(bindings.stream().anyMatch(b -> (BASE + ".jobs").equals(b.getExchange())));
        assertTrue(bindings.stream().anyMatch(b -> b.getExchange().endsWith(".dlx.ex")));
    }
}
