/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.guard;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class RunnerStuckSnapshotTest {

    private static Message msg(String json) {
        return new Message(json.getBytes(StandardCharsets.UTF_8), new MessageProperties());
    }

    @Test
    void from_emptyBodyYieldsNull() {
        assertNull(RunnerStuckSnapshot.from(msg("")));
    }

    @Test
    void from_malformedJsonYieldsNull() {
        assertNull(RunnerStuckSnapshot.from(msg("{bad")));
    }

    @Test
    void from_validJson_roundTrips() {
        var s = new RunnerStuckSnapshot(5L);
        assertEquals(s, RunnerStuckSnapshot.from(msg(s.jsonify())));
    }

    @Test
    void runner_factory_returnsStubById() {
        assertEquals(5L, new RunnerStuckSnapshot(5L).runner().id());
    }
}
