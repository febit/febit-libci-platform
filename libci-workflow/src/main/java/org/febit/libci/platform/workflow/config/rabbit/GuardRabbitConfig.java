/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.config.rabbit;

import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Declarable;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import org.febit.libci.platform.common.rabbit.RabbitNaming;
import org.febit.libci.platform.workflow.guard.GuardConst.RoutingKeys;

import lombok.extern.slf4j.Slf4j;

import java.util.ArrayList;
import java.util.List;

@Slf4j
@Configuration(proxyBeanMethods = false)
@lombok.RequiredArgsConstructor
public class GuardRabbitConfig {

    private final GuardRabbitProps props;

    @Bean
    public Declarables guardTopology(
            @Qualifier(DelayConfig.READY_EXCHANGE_NAME)
            TopicExchange readyExchange
    ) {
        var dlq = RabbitNaming.ofBase(props.queue()).withDlx();
        var dlx = new DirectExchange(dlq.exchange(), true, false);
        var queue = QueueBuilder.durable(props.queue())
                .deadLetterExchange(dlx.getName())
                .deadLetterRoutingKey(dlq.queue())
                .build();
        var dead = QueueBuilder.durable(dlq.queue()).build();
        var routingKeys = List.of(
                RoutingKeys.STUCK_PIPELINE,
                RoutingKeys.STUCK_JOB,
                RoutingKeys.STUCK_DELAYED_JOB,
                RoutingKeys.STUCK_RUNNER,
                RoutingKeys.CLEANUP,
                RoutingKeys.ORPHAN
        );
        var items = new ArrayList<Declarable>();
        items.add(dlx);
        items.add(queue);
        items.add(dead);
        items.add(BindingBuilder.bind(dead).to(dlx).with(dlq.queue()));
        for (var rk : routingKeys) {
            items.add(BindingBuilder.bind(queue).to(readyExchange).with(rk));
        }
        log.info(
                "[Guard] Queue declared queue={} dlq={} readyExchange={} routingKeys={}",
                queue.getName(), dead.getName(), readyExchange.getName(), routingKeys
        );
        return new Declarables(items);
    }
}
