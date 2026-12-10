/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.systeminfo;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.listener.adapter.HandlerAdapter;
import org.springframework.amqp.rabbit.connection.Connection;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.listener.AbstractMessageListenerContainer;
import org.springframework.amqp.rabbit.listener.RabbitListenerEndpointRegistry;
import org.springframework.amqp.rabbit.listener.adapter.MessagingMessageListenerAdapter;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.messaging.handler.invocation.InvocableHandlerMethod;

import org.febit.libci.platform.common.domain.systeminfo.SystemInfoCategoryVO;
import org.febit.libci.platform.common.domain.systeminfo.SystemInfoItemVO;
import org.febit.libci.platform.common.domain.systeminfo.SystemInfoSensitivity;
import org.febit.libci.platform.console.config.CdcRabbitProps;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.febit.libci.platform.test.mock.GenericMocks.mockProvider;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class RabbitInfoProviderTest {

    private static RabbitInfoProvider newProvider(
            ObjectProvider<ConnectionFactory> cfProvider,
            ObjectProvider<RabbitListenerEndpointRegistry> listenerProvider
    ) {
        return new RabbitInfoProvider(
                cfProvider, listenerProvider,
                mock(CdcRabbitProps.class)
        );
    }

    @Test
    void exposesPlaceholderWhenConnectionFactoryAbsent() {
        var cfProvider = mockProvider(ConnectionFactory.class);
        var listenerProvider = mockProvider(RabbitListenerEndpointRegistry.class);
        when(cfProvider.getIfAvailable()).thenReturn(null);

        var cats = newProvider(cfProvider, listenerProvider).categories().toList();
        assertThat(cats).hasSize(1);
        SystemInfoCategoryVO cat = cats.get(0);
        assertEquals("middleware-rabbitmq", cat.key());
        assertEquals(SystemInfoSensitivity.RESTRICTED, cat.sensitivity());
        assertThat(cat.items()).isEmpty();
    }

    @Test
    void keysListenersByQueueWithOwningListener() throws Exception {
        var cf = mock(ConnectionFactory.class);
        var conn = mock(Connection.class);
        when(cf.createConnection()).thenReturn(conn);
        when(conn.isOpen()).thenReturn(true);
        var cfProvider = mockProvider(ConnectionFactory.class);
        when(cfProvider.getIfAvailable()).thenReturn(cf);

        var listener = new SampleListener();
        var method = SampleListener.class.getMethod("on", Message.class);
        var adapter = new MessagingMessageListenerAdapter(listener, method);
        adapter.setHandlerAdapter(new HandlerAdapter(new InvocableHandlerMethod(listener, method)));

        var container = mock(AbstractMessageListenerContainer.class);
        when(container.isRunning()).thenReturn(true);
        when(container.getQueueNames()).thenReturn(new String[]{"workflow.cdc.v1.metrics.q"});
        when(container.getMessageListener()).thenReturn(adapter);

        var registry = mock(RabbitListenerEndpointRegistry.class);
        when(registry.getListenerContainerIds()).thenReturn(Set.of("container#1"));
        when(registry.getListenerContainer("container#1")).thenReturn(container);
        var listenerProvider = mockProvider(RabbitListenerEndpointRegistry.class);
        when(listenerProvider.getIfAvailable()).thenReturn(registry);

        var listeners = newProvider(cfProvider, listenerProvider).categories().toList().get(1);

        assertEquals("rabbitmq-listeners", listeners.key());
        assertThat(listeners.items()).extracting(SystemInfoItemVO::key)
                .containsExactly("listenerCount", "workflow.cdc.v1.metrics.q");
        assertEquals("1", listeners.items().get(0).value());
        assertEquals("SampleListener.on · running", listeners.items().get(1).value());
    }

    public static class SampleListener {
        public void on(Message message) {
        }
    }
}
