/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.config.rabbit;

import org.febit.common.rabbit.delay.DelayQueueMetrics;
import org.febit.common.rabbit.delay.DelayQueueOptions;
import org.febit.common.rabbit.delay.RabbitDelayQueue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import org.febit.libci.platform.workflow.component.GuardMetrics;

import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

import java.time.Duration;

@Slf4j
@Configuration(proxyBeanMethods = false)
@lombok.RequiredArgsConstructor
public class DelayConfig {

    public static final String READY_EXCHANGE_NAME = "delayQueueReadyExchange";
    public static final String DELAY_QUEUE_BEAN_NAME = "rabbitDelayQueue";

    private final DelayProps props;
    private final GuardMetrics metrics;

    @Bean(name = READY_EXCHANGE_NAME)
    public TopicExchange readyExchange() {
        return new TopicExchange(props.readyExchange(), true, false);
    }

    @Bean(name = DELAY_QUEUE_BEAN_NAME)
    public RabbitDelayQueue rabbitDelayQueue(ConnectionFactory connectionFactory) {
        var options = DelayQueueOptions.builder()
                .name(props.name())
                .connectionFactory(connectionFactory)
                .readyExchange(props.readyExchange())
                .metrics(new DelayQueueMetricsImpl(metrics.delay()))
                .build();
        return options.createQueue();
    }

    private record DelayQueueMetricsImpl(GuardMetrics.Delay metric) implements DelayQueueMetrics {

        @Override
        public void onOffer(String id, String routingKey) {
            metric.armed();
        }

        @Override
        public void onRehop(String id, int attempts, Duration delay) {
            metric.rehop();
        }

        @Override
        public void onPublishReady(String id, String routingKey) {
            metric.fired();
        }

        @Override
        public void onDeadLetter(@Nullable String id, int attempts, String reason) {
            log.error("[Delay] dead-lettered id={} attempts={} reason={}", id, attempts, reason);
            metric.deadLettered();
        }
    }
}
