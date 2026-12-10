/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.config.rabbit;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GuardRabbitConfigTest {

    @Test
    void guardQueueDeadLettersToDlq() {
        var config = new GuardRabbitConfig(new GuardRabbitProps("guard.v1.q"));
        var declarables = config.guardTopology(new TopicExchange("ready.ex", true, false));

        var main = declarables.getDeclarablesByType(Queue.class).stream()
                .filter(q -> "guard.v1.q".equals(q.getName()))
                .findFirst()
                .orElseThrow();
        assertEquals("guard.v1.q.dlx.ex", main.getArguments().get("x-dead-letter-exchange"));
        assertEquals("guard.v1.q.dlx.q", main.getArguments().get("x-dead-letter-routing-key"));

        assertTrue(declarables.getDeclarablesByType(DirectExchange.class).stream()
                .anyMatch(ex -> "guard.v1.q.dlx.ex".equals(ex.getName())));
        assertTrue(declarables.getDeclarablesByType(Queue.class).stream()
                .anyMatch(q -> "guard.v1.q.dlx.q".equals(q.getName())));
    }
}
