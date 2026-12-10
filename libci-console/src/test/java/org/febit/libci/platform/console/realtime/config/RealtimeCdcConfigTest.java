/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.realtime.config;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Binding;

import org.febit.libci.platform.console.config.CdcRabbitProps;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RealtimeCdcConfigTest {

    private static final String BASE = "workflow.cdc.v1";

    private static RealtimeCdcConfig config() {
        return new RealtimeCdcConfig(new CdcRabbitProps(BASE, BASE));
    }

    @Test
    void queueIsExclusiveNonDurableAutoDelete() {
        var queue = config().realtimeCdcQueue();

        // RabbitMQ 4 rejects non-exclusive transient queues (transient_nonexcl_queues).
        assertTrue(queue.isExclusive(), "per-instance queue must be exclusive");
        assertTrue(queue.isAutoDelete());
        assertFalse(queue.isDurable());
        assertTrue(queue.getName().startsWith(BASE + ".realtime."), queue.getName());
    }

    @Test
    void topologyBindsQueueToAllStateFanouts() {
        var config = config();
        var queue = config.realtimeCdcQueue();
        var declarables = config.realtimeCdcTopology(queue);

        var exchanges = declarables.getDeclarablesByType(Binding.class).stream()
                .map(b -> b.getExchange())
                .sorted()
                .toList();

        assertEquals(
                List.of(BASE + ".jobs", BASE + ".pipelines", BASE + ".stages"),
                exchanges
        );
    }
}
