/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.webhook.config;

import org.febit.common.rabbit.delay.DelayQueueOptions;
import org.febit.common.rabbit.delay.RabbitDelayQueue;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import org.febit.libci.platform.common.rabbit.RabbitNaming;

@Configuration
public class WebhookRabbitConfig {

    private static RabbitNaming parkingNaming() {
        return RabbitNaming.ofBase(WebhookRouting.TRIGGER_BASE).withDlx().withDlx();
    }

    @Bean(name = WebhookBeanNames.TRIGGER_EXCHANGE_BEAN_NAME)
    public TopicExchange webhookTriggerExchange() {
        return new TopicExchange(WebhookRouting.TRIGGER_EXCHANGE, true, false);
    }

    @Bean(name = WebhookBeanNames.TRIGGER_RABBIT_TEMPLATE_BEAN_NAME)
    public RabbitTemplate webhookTriggerRabbitTemplate(ConnectionFactory connectionFactory) {
        return new RabbitTemplate(connectionFactory);
    }

    @Bean(name = WebhookBeanNames.PIPELINE_TRIGGER_QUEUE_BEAN_NAME)
    public Queue pipelineTriggerQueue() {
        var naming = RabbitNaming.ofBase(WebhookRouting.TRIGGER_BASE);
        return QueueBuilder.durable(naming.queue())
                .withArgument("x-dead-letter-exchange", naming.withDlx().exchange())
                .withArgument("x-dead-letter-routing-key", naming.withDlx().queue())
                .build();
    }

    @Bean
    public Binding webhookTriggerBinding(
            @Qualifier(WebhookBeanNames.TRIGGER_EXCHANGE_BEAN_NAME)
            TopicExchange webhookTriggerExchange,
            @Qualifier(WebhookBeanNames.PIPELINE_TRIGGER_QUEUE_BEAN_NAME)
            Queue pipelineTriggerQueue
    ) {
        return BindingBuilder.bind(pipelineTriggerQueue)
                .to(webhookTriggerExchange)
                .with(WebhookRouting.BINDING_KEY_ALL);
    }

    @Bean(name = WebhookBeanNames.TRIGGER_DLX_EXCHANGE_BEAN_NAME)
    public TopicExchange webhookTriggerDlxExchange() {
        var naming = RabbitNaming.ofBase(WebhookRouting.TRIGGER_BASE).withDlx();
        return new TopicExchange(naming.exchange(), true, false);
    }

    @Bean(name = WebhookBeanNames.PIPELINE_TRIGGER_DLQ_BEAN_NAME)
    public Queue pipelineTriggerDlq() {
        var dlx = RabbitNaming.ofBase(WebhookRouting.TRIGGER_BASE).withDlx();
        return QueueBuilder.durable(dlx.queue())
                .withArgument("x-dead-letter-exchange", dlx.withDlx().exchange())
                .withArgument("x-dead-letter-routing-key", dlx.queue())
                .build();
    }

    @Bean
    public Binding pipelineTriggerDlqBinding(
            @Qualifier(WebhookBeanNames.TRIGGER_DLX_EXCHANGE_BEAN_NAME)
            TopicExchange webhookTriggerDlxExchange,
            @Qualifier(WebhookBeanNames.PIPELINE_TRIGGER_DLQ_BEAN_NAME)
            Queue pipelineTriggerDlq
    ) {
        return BindingBuilder.bind(pipelineTriggerDlq)
                .to(webhookTriggerDlxExchange)
                .with(pipelineTriggerDlq.getName());
    }

    @Bean(name = WebhookBeanNames.TRIGGER_PARKING_EXCHANGE_BEAN_NAME)
    public TopicExchange webhookTriggerParkingExchange() {
        var naming = parkingNaming();
        return new TopicExchange(naming.exchange(), true, false);
    }

    @Bean(name = WebhookBeanNames.TRIGGER_PARKING_QUEUE_BEAN_NAME)
    public Queue webhookTriggerParkingQueue() {
        var naming = parkingNaming();
        return QueueBuilder.durable(naming.queue())
                .build();
    }

    @Bean
    public Binding webhookTriggerParkingBinding(
            @Qualifier(WebhookBeanNames.TRIGGER_PARKING_EXCHANGE_BEAN_NAME)
            TopicExchange webhookTriggerParkingExchange,
            @Qualifier(WebhookBeanNames.TRIGGER_PARKING_QUEUE_BEAN_NAME)
            Queue webhookTriggerParkingQueue
    ) {
        var naming = RabbitNaming.ofBase(WebhookRouting.TRIGGER_BASE).withDlx();
        return BindingBuilder.bind(webhookTriggerParkingQueue)
                .to(webhookTriggerParkingExchange)
                .with(naming.queue());
    }

    @Bean(name = WebhookBeanNames.RETRY_DELAY_QUEUE_BEAN_NAME)
    public RabbitDelayQueue webhookRetryDelayQueue(ConnectionFactory connectionFactory) {
        var name = RabbitNaming.ofBase(WebhookRouting.TRIGGER_BASE).withDelayed().base();
        return DelayQueueOptions.builder()
                .name(name)
                .connectionFactory(connectionFactory)
                .readyExchange(WebhookRouting.TRIGGER_EXCHANGE)
                .build()
                .createQueue();
    }

    @Bean(name = WebhookBeanNames.LISTENER_CONTAINER_FACTORY_BEAN_NAME)
    public SimpleRabbitListenerContainerFactory webhookListenerContainerFactory(
            ConnectionFactory connectionFactory,
            WebhookConsumerProps consumer
    ) {
        var factory = new SimpleRabbitListenerContainerFactory();
        factory.setConnectionFactory(connectionFactory);
        factory.setDefaultRequeueRejected(false);
        factory.setConcurrentConsumers(consumer.concurrency());
        factory.setPrefetchCount(consumer.prefetch());
        factory.setMissingQueuesFatal(consumer.missingQueuesFatal());
        return factory;
    }
}
