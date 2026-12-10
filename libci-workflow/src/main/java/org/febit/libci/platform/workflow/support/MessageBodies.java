/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.support;

import org.febit.lang.jackson.JacksonUtils;
import org.springframework.amqp.core.Message;

import lombok.experimental.UtilityClass;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

import java.nio.charset.StandardCharsets;

/**
 * JSON payloads of Rabbit messages: an unreadable body must be dropped, never propagated.
 */
@Slf4j
@UtilityClass
public class MessageBodies {

    public static @Nullable <T> T decode(Message message, Class<T> type) {
        var json = new String(message.getBody(), StandardCharsets.UTF_8);
        if (json.isEmpty()) {
            return null;
        }
        try {
            return JacksonUtils.parse(json, type);
        } catch (RuntimeException e) {
            log.error(
                    "[Workflow] Failed to parse {} from message, discarding routingKey={} bodyLength={}",
                    type.getSimpleName(),
                    message.getMessageProperties().getReceivedRoutingKey(),
                    message.getBody().length,
                    e
            );
            return null;
        }
    }
}
