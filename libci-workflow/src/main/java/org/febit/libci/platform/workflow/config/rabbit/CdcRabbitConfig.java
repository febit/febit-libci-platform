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
import org.springframework.amqp.core.FanoutExchange;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.boot.rabbitmq.autoconfigure.SimpleRabbitListenerContainerFactoryConfigurer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import org.febit.libci.platform.common.rabbit.RabbitNaming;
import org.febit.libci.platform.workflow.contract.CdcConst.Exchanges;
import org.febit.libci.platform.workflow.contract.CdcConst.RoutingKeys;

import lombok.extern.slf4j.Slf4j;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

@Slf4j
@Configuration
@lombok.RequiredArgsConstructor
public class CdcRabbitConfig {

    private final CdcRabbitProps props;
    private final ConnectionFactory connectionFactory;

    @Bean
    public SimpleRabbitListenerContainerFactory cdcGuardListenerContainerFactory(
            SimpleRabbitListenerContainerFactoryConfigurer configurer
    ) {
        var factory = new SimpleRabbitListenerContainerFactory();
        configurer.configure(factory, connectionFactory);
        // A rejected guard message must go to the DLX, never back into the main queue.
        factory.setDefaultRequeueRejected(false);
        return factory;
    }

    private static void declareQueue(
            Consumer<Declarable> sink,
            RabbitNaming naming,
            TopicExchange exchange,
            String... routingKeys
    ) {
        var dlq = naming.withDlx();
        var dlx = new DirectExchange(dlq.exchange(), true, false);
        var main = QueueBuilder.durable(naming.queue())
                .deadLetterExchange(dlx.getName())
                .deadLetterRoutingKey(dlq.queue())
                .build();
        var dlqQueue = QueueBuilder.durable(dlq.queue()).build();

        log.info(
                "[CDC] Queue declared main={} dlx={} dlq={} routingKeys={}",
                main.getName(), dlx.getName(), dlqQueue.getName(), routingKeys
        );

        sink.accept(dlx);
        sink.accept(main);
        sink.accept(dlqQueue);
        for (var key : routingKeys) {
            sink.accept(BindingBuilder.bind(main).to(exchange).with(key));
        }
        sink.accept(BindingBuilder.bind(dlqQueue).to(dlx).with(dlq.queue()));
    }

    @Bean
    public RabbitNaming cdcPersistenceQueueNaming() {
        return RabbitNaming.ofBase(props.queue()).with("persistence");
    }

    @Bean
    public RabbitNaming cdcMetricsQueueNaming() {
        return RabbitNaming.ofBase(props.queue()).with("metrics");
    }

    @Bean
    public RabbitNaming cdcLifecycleQueueNaming() {
        return RabbitNaming.ofBase(props.queue()).with("lifecycle");
    }

    @Bean
    public RabbitNaming cdcGuardQueueNaming() {
        return RabbitNaming.ofBase(props.queue()).with("guard");
    }

    @Bean
    public RabbitNaming cdcActivityQueueNaming() {
        return RabbitNaming.ofBase(props.queue()).with("activity");
    }

    private static void declareFanout(
            List<Declarable> items,
            TopicExchange source,
            String fanoutName,
            String routingKey
    ) {
        var fanout = new FanoutExchange(fanoutName, true, false);
        items.add(fanout);
        items.add(BindingBuilder.bind(fanout).to(source).with(routingKey));
        log.info("[CDC] Fanout declared exchange={} boundTo={} routingKey={}", fanoutName, source.getName(), routingKey);
    }

    @Bean
    public Declarables cdcTopology() {
        var items = new ArrayList<Declarable>();

        var exchange = new TopicExchange(props.exchange(), true, false);
        items.add(exchange);

        declareFanout(items, exchange, Exchanges.pipelineFanout(props.exchange()), RoutingKeys.PIPELINES);
        declareFanout(items, exchange, Exchanges.stageFanout(props.exchange()), RoutingKeys.STAGES);
        declareFanout(items, exchange, Exchanges.jobFanout(props.exchange()), RoutingKeys.JOBS);

        declareQueue(
                items::add, cdcPersistenceQueueNaming(), exchange,
                RoutingKeys.PIPELINES, RoutingKeys.STAGES, RoutingKeys.JOBS
        );
        declareQueue(
                items::add, cdcMetricsQueueNaming(), exchange,
                RoutingKeys.PIPELINES, RoutingKeys.STAGES, RoutingKeys.JOBS
        );
        declareQueue(items::add, cdcLifecycleQueueNaming(), exchange, RoutingKeys.STAGES, RoutingKeys.JOBS);
        declareQueue(
                items::add, cdcGuardQueueNaming(), exchange,
                RoutingKeys.PIPELINES, RoutingKeys.JOBS, RoutingKeys.RUNNERS
        );
        declareQueue(items::add, cdcActivityQueueNaming(), exchange, RoutingKeys.PIPELINES);
        return new Declarables(items);
    }
}
