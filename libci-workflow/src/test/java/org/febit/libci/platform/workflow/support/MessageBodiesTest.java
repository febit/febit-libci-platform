/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.support;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

class MessageBodiesTest {

    record Sample(String name, int value) {
    }

    @Test
    void decodesValidJson() {
        var json = "{\"name\":\"x\",\"value\":2}";
        var msg = new Message(json.getBytes(StandardCharsets.UTF_8), new MessageProperties());
        assertThat(MessageBodies.decode(msg, Sample.class)).isEqualTo(new Sample("x", 2));
    }

    @Test
    void returnsNullForEmptyBody() {
        var msg = new Message(new byte[0], new MessageProperties());
        assertThat(MessageBodies.decode(msg, Sample.class)).isNull();
    }

    @Test
    void returnsNullAndDiscardsUnreadableBody() {
        var msg = new Message("not-json{".getBytes(StandardCharsets.UTF_8), new MessageProperties());
        assertThat(MessageBodies.decode(msg, Sample.class)).isNull();
    }
}
