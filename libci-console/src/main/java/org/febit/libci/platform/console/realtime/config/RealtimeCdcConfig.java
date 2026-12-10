/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.realtime.config;

import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Declarable;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.FanoutExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import org.febit.libci.platform.common.util.InstanceId;
import org.febit.libci.platform.console.config.CdcRabbitProps;
import org.febit.libci.platform.workflow.contract.CdcConst;

import lombok.extern.slf4j.Slf4j;

import java.util.ArrayList;
import java.util.List;

@Slf4j
@Configuration
@lombok.RequiredArgsConstructor
public class RealtimeCdcConfig {

    private final CdcRabbitProps props;

    private static List<String> fanouts(String exchange) {
        return List.of(
                CdcConst.Exchanges.pipelineFanout(exchange),
                CdcConst.Exchanges.stageFanout(exchange),
                CdcConst.Exchanges.jobFanout(exchange)
        );
    }

    @Bean
    public Queue realtimeCdcQueue() {
        var name = CdcConst.Queues.realtime(props.queue(), InstanceId.get());
        log.info("[Realtime] CDC queue declared queue={} instance={}", name, InstanceId.get());
        // exclusive is mandatory: RabbitMQ 4 rejects non-durable, non-exclusive queues (transient_nonexcl_queues).
        return QueueBuilder.nonDurable(name)
                .exclusive()
                .autoDelete()
                .build();
    }

    @Bean
    public Declarables realtimeCdcTopology(Queue realtimeCdcQueue) {
        var fanouts = fanouts(props.exchange());
        var items = new ArrayList<Declarable>(fanouts.size());
        for (var name : fanouts) {
            items.add(BindingBuilder.bind(realtimeCdcQueue).to(new FanoutExchange(name, true, false)));
        }
        log.info("[Realtime] CDC topology queue={} fanouts={}", realtimeCdcQueue.getName(), fanouts);
        return new Declarables(items);
    }
}
