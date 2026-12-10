/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.config;

import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.FanoutExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import org.febit.libci.platform.common.rabbit.RabbitNaming;
import org.febit.libci.platform.common.util.InstanceId;
import org.febit.libci.platform.workflow.contract.CdcConst;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@Configuration
@lombok.RequiredArgsConstructor
public class ScheduledJobCdcConfig {

    private final CdcRabbitProps props;

    @Bean
    public SimpleRabbitListenerContainerFactory scheduledJobCdcListenerContainerFactory(ConnectionFactory connectionFactory) {
        var factory = new SimpleRabbitListenerContainerFactory();
        factory.setConnectionFactory(connectionFactory);
        factory.setDefaultRequeueRejected(false);
        return factory;
    }

    @Bean
    public Queue scheduledJobCdcQueue() {
        var instance = InstanceId.get();
        var name = CdcConst.Queues.scheduledJobs(props.queue(), instance);
        var dlq = RabbitNaming.ofBase(name).withDlx();
        log.info("[JobIndex] CDC queue declared queue={} dlq={} instance={}", name, dlq.queue(), instance);
        // exclusive is mandatory: RabbitMQ 4 rejects non-durable, non-exclusive queues (transient_nonexcl_queues).
        return QueueBuilder.nonDurable(name)
                .exclusive()
                .autoDelete()
                .deadLetterExchange(dlq.exchange())
                .deadLetterRoutingKey(dlq.queue())
                .build();
    }

    @Bean
    public Declarables scheduledJobCdcTopology(Queue scheduledJobCdcQueue) {
        var fanout = new FanoutExchange(CdcConst.Exchanges.jobFanout(props.exchange()), true, false);
        var dlq = RabbitNaming.ofBase(scheduledJobCdcQueue.getName()).withDlx();
        var dlx = new DirectExchange(dlq.exchange(), true, false);
        var dead = QueueBuilder.durable(dlq.queue()).build();
        log.info(
                "[JobIndex] CDC topology queue={} fanout={} dlx={} dlq={} instance={}",
                scheduledJobCdcQueue.getName(), fanout.getName(), dlx.getName(), dead.getName(), InstanceId.get()
        );
        return new Declarables(
                dlx,
                dead,
                BindingBuilder.bind(scheduledJobCdcQueue).to(fanout),
                BindingBuilder.bind(dead).to(dlx).with(dlq.queue())
        );
    }
}
