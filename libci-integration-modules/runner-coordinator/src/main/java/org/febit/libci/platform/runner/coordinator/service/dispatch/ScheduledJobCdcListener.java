/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.service.dispatch;

import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import org.febit.libci.platform.workflow.contract.cdc.CdcConvert;
import org.febit.libci.platform.workflow.contract.cdc.event.CdcEvent;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@lombok.RequiredArgsConstructor
public class ScheduledJobCdcListener {

    private final ScheduledJobIndex jobIndex;

    /**
     * concurrency must stay 1: parallel consumers on one queue break revision order.
     */
    @RabbitListener(
            queues = "#{scheduledJobCdcQueue.name}",
            concurrency = "1",
            containerFactory = "scheduledJobCdcListenerContainerFactory"
    )
    public void on(Message message) {
        CdcEvent event;
        try {
            event = CdcConvert.toEvent(message.getBody());
        } catch (RuntimeException e) {
            log.warn("[JobIndex] Undecodable CDC message routingKey={}", routingKeyOf(message), e);
            throw new IllegalStateException(
                    "Undecodable CDC message, routingKey=" + routingKeyOf(message), e
            );
        }
        if (event == null) {
            log.debug("[JobIndex] Ignore CDC message without job event routingKey={}", routingKeyOf(message));
            return;
        }
        jobIndex.onEvent(event);
    }

    private static String routingKeyOf(Message message) {
        return message.getMessageProperties().getReceivedRoutingKey();
    }
}
