/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.realtime.rabbit;

import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import org.febit.libci.platform.console.realtime.RealtimeStateBroadcaster;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@lombok.RequiredArgsConstructor
public class RealtimeCdcListener {

    private final RealtimeStateBroadcaster broadcaster;

    @RabbitListener(queues = "#{realtimeCdcQueue.name}", concurrency = "1")
    public void on(Message message) {
        var event = RealtimeCdcConvert.toEvent(message);
        if (event == null) {
            log.debug(
                    "[Realtime] CDC message ignored: not a state event routingKey={}",
                    message.getMessageProperties().getReceivedRoutingKey()
            );
            return;
        }
        broadcaster.broadcast(event);
    }
}
