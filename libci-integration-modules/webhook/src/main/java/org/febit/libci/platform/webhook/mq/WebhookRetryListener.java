/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.webhook.mq;

import org.febit.common.rabbit.delay.DelayMessage;
import org.febit.common.rabbit.delay.DelayQueuePublishException;
import org.febit.common.rabbit.delay.RabbitDelayQueue;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import org.febit.libci.platform.webhook.config.WebhookBeanNames;
import org.febit.libci.platform.webhook.service.WebhookRetryPolicy;

import lombok.extern.slf4j.Slf4j;

import java.nio.charset.StandardCharsets;

@Slf4j
@Component
@lombok.RequiredArgsConstructor
public class WebhookRetryListener {

    private final WebhookRetryPolicy policy;

    @Qualifier(WebhookBeanNames.RETRY_DELAY_QUEUE_BEAN_NAME)
    private final RabbitDelayQueue retryDelayQueue;

    @RabbitListener(
            queues = "#{@" + WebhookBeanNames.PIPELINE_TRIGGER_DLQ_BEAN_NAME + ".getName()}",
            containerFactory = WebhookBeanNames.LISTENER_CONTAINER_FACTORY_BEAN_NAME
    )
    public void on(Message message) {
        var properties = message.getMessageProperties();
        var messageId = properties.getMessageId();
        var plan = policy.planAndAdvance(properties.getHeaders(), properties.getReceivedRoutingKey());
        switch (plan) {
            case WebhookRetryPolicy.RetryPlan.Exhausted exhausted -> {
                // Throwing (not acking) parks the message via nack requeue=false instead of dropping it.
                log.error(
                        "[Webhook] Retry exhausted: messageId={} retries={}/{}",
                        messageId, exhausted.retriesUsed(), exhausted.maxRetries()
                );
                throw new IllegalStateException("webhook trigger exhausted retries: " + messageId);
            }
            case WebhookRetryPolicy.RetryPlan.Reschedule reschedule -> {
                try {
                    retryDelayQueue.offer(DelayMessage.builder()
                            .routingKey(reschedule.routingKey())
                            .headers(reschedule.headers())
                            .deadline(reschedule.deadline())
                            .jsonContent(new String(message.getBody(), StandardCharsets.UTF_8))
                            .build());
                    log.info(
                            "[Webhook] Retry rescheduled messageId={} retries={}/{} rk={} eta={}",
                            messageId, reschedule.nextRetry(), reschedule.maxRetries(),
                            reschedule.routingKey(), reschedule.deadline()
                    );
                } catch (DelayQueuePublishException ex) {
                    // Rethrow so the message reaches the DLX parking queue instead of being dropped.
                    log.error(
                            "[Webhook] Failed to reschedule retry: messageId={} retries={}/{} rk={}",
                            messageId, reschedule.nextRetry(), reschedule.maxRetries(), reschedule.routingKey(), ex
                    );
                    throw ex;
                }
            }
        }
    }
}
