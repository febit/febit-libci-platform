/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.config.rabbit;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.boot.rabbitmq.autoconfigure.SimpleRabbitListenerContainerFactoryConfigurer;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class ListenerContainerFactoryRetryTest {

    @Test
    void guardFactoryInheritsGlobalListenerConfig() {
        var configurer = mock(SimpleRabbitListenerContainerFactoryConfigurer.class);
        var connectionFactory = mock(ConnectionFactory.class);
        var config = new CdcRabbitConfig(mock(CdcRabbitProps.class), connectionFactory);

        var factory = config.cdcGuardListenerContainerFactory(configurer);

        verify(configurer).configure(factory, connectionFactory);
    }

    @Test
    void delayedJobFactoryInheritsGlobalListenerConfig() {
        var configurer = mock(SimpleRabbitListenerContainerFactoryConfigurer.class);
        var connectionFactory = mock(ConnectionFactory.class);
        var config = new DelayedJobRabbitConfig();

        var factory = config.delayedJobListenerContainerFactory(connectionFactory, configurer);

        verify(configurer).configure(factory, connectionFactory);
    }
}
