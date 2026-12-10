/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.config.rabbit;

import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.rabbitmq.autoconfigure.SimpleRabbitListenerContainerFactoryConfigurer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import org.febit.libci.platform.common.rabbit.RabbitNaming;
import org.febit.libci.platform.workflow.config.LifecycleAdvanceProps;
import org.febit.libci.platform.workflow.config.LifecycleConst;

import lombok.extern.slf4j.Slf4j;

import java.util.List;

@Slf4j
@Configuration(proxyBeanMethods = false)
@lombok.RequiredArgsConstructor
public class DelayedJobRabbitConfig {

    public static final String QUEUE_NAMING_BEAN_NAME = "delayedJobQueueNaming";
    public static final String QUEUE_SPEL = "#{" + QUEUE_NAMING_BEAN_NAME + ".queue()}";

    @Bean(QUEUE_NAMING_BEAN_NAME)
    public RabbitNaming delayedJobQueueNaming(LifecycleAdvanceProps props) {
        return RabbitNaming.ofBase(props.delayQueue().job());
    }

    @Bean
    public SimpleRabbitListenerContainerFactory delayedJobListenerContainerFactory(
            ConnectionFactory connectionFactory,
            SimpleRabbitListenerContainerFactoryConfigurer configurer
    ) {
        var factory = new SimpleRabbitListenerContainerFactory();
        configurer.configure(factory, connectionFactory);
        factory.setDefaultRequeueRejected(false);
        return factory;
    }

    @Bean
    public Declarables delayedJobTopology(
            @Qualifier(DelayConfig.READY_EXCHANGE_NAME)
            TopicExchange readyExchange,
            @Qualifier(QUEUE_NAMING_BEAN_NAME)
            RabbitNaming naming
    ) {
        var dlq = naming.withDlx();
        var dlx = new DirectExchange(dlq.exchange(), true, false);
        var queue = QueueBuilder.durable(naming.queue())
                .deadLetterExchange(dlx.getName())
                .deadLetterRoutingKey(dlq.queue())
                .build();
        var dead = QueueBuilder.durable(dlq.queue()).build();
        var binding = BindingBuilder.bind(queue)
                .to(readyExchange)
                .with(LifecycleConst.RoutingKeys.DELAYED_JOB);
        var deadBinding = BindingBuilder.bind(dead).to(dlx).with(dlq.queue());
        log.info(
                "[Delayed] Queue declared queue={} dlq={} readyExchange={} routingKey={}",
                queue.getName(), dead.getName(), readyExchange.getName(), LifecycleConst.RoutingKeys.DELAYED_JOB
        );
        return new Declarables(List.of(dlx, queue, dead, binding, deadBinding));
    }
}
