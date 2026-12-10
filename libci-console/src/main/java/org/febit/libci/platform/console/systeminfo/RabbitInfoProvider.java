/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.systeminfo;

import org.springframework.amqp.core.MessageListenerContainer;
import org.springframework.amqp.listener.adapter.HandlerAdapter;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.listener.AbstractMessageListenerContainer;
import org.springframework.amqp.rabbit.listener.RabbitListenerEndpointRegistry;
import org.springframework.amqp.rabbit.listener.adapter.MessagingMessageListenerAdapter;
import org.springframework.aop.support.AopUtils;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.util.ReflectionUtils;

import org.febit.libci.platform.common.domain.systeminfo.SystemInfoCategory;
import org.febit.libci.platform.common.domain.systeminfo.SystemInfoCategoryVO;
import org.febit.libci.platform.common.domain.systeminfo.SystemInfoData;
import org.febit.libci.platform.common.domain.systeminfo.SystemInfoItemVO;
import org.febit.libci.platform.common.domain.systeminfo.SystemInfoSensitivity;
import org.febit.libci.platform.common.domain.systeminfo.SystemInfoSource;
import org.febit.libci.platform.common.domain.systeminfo.SystemInfoValueType;
import org.febit.libci.platform.common.systeminfo.SystemInfoProvider;
import org.febit.libci.platform.console.config.CdcRabbitProps;

import org.jspecify.annotations.Nullable;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;
import java.util.stream.Stream;

import static org.febit.lang.util.Defaults.nvl;

@Order(SystemInfoProvider.ORDER_MIDDLEWARE)
@Component
@lombok.RequiredArgsConstructor
public class RabbitInfoProvider implements SystemInfoProvider {

    private static final String KEY = "middleware-rabbitmq";
    private static final String TITLE = "RabbitMQ";
    private static final String LISTENERS_KEY = "rabbitmq-listeners";
    private static final String LISTENERS_TITLE = "Listeners";
    private static final String STATE_SEPARATOR = " · ";

    private static final @Nullable Field HANDLER_ADAPTER = findHandlerAdapter();

    private final ObjectProvider<ConnectionFactory> rabbitProvider;
    private final ObjectProvider<RabbitListenerEndpointRegistry> rabbitListenerProvider;
    private final CdcRabbitProps cdcRabbitProps;

    private static @Nullable Field findHandlerAdapter() {
        var field = ReflectionUtils.findField(MessagingMessageListenerAdapter.class, "handlerAdapter");
        if (field == null) {
            return null;
        }
        ReflectionUtils.makeAccessible(field);
        return field;
    }

    private static @Nullable String listenerOwner(MessageListenerContainer container) {
        if (HANDLER_ADAPTER == null || !(container instanceof AbstractMessageListenerContainer c)) {
            return null;
        }
        if (!(c.getMessageListener() instanceof MessagingMessageListenerAdapter adapter)) {
            return null;
        }
        var handler = (HandlerAdapter) ReflectionUtils.getField(HANDLER_ADAPTER, adapter);
        if (handler == null) {
            return null;
        }
        var bean = handler.getBean();
        if (bean == null) {
            return null;
        }
        var owner = AopUtils.getTargetClass(bean).getSimpleName();
        var method = handler.getMethod();
        return method == null ? owner : owner + "." + method.getName();
    }

    private static List<String> queueNames(MessageListenerContainer container) {
        if (!(container instanceof AbstractMessageListenerContainer c)) {
            return List.of();
        }
        return Stream.of(c.getQueueNames())
                .filter(name -> !name.isBlank())
                .toList();
    }

    private static String describeListener(String containerId, MessageListenerContainer container) {
        var owner = listenerOwner(container);
        var state = container.isRunning() ? "running" : "stopped";
        return nvl(owner, containerId) + STATE_SEPARATOR + state;
    }

    @Override
    public Stream<SystemInfoCategoryVO> categories() {
        var cf = rabbitProvider.getIfAvailable();
        if (cf == null) {
            return Stream.of(SystemInfoCategoryVO.ofUnavailable(RabbitInfo.class));
        }
        return Stream.of(
                SystemInfoCategoryVO.of(describe(cf)),
                SystemInfoCategoryVO.builder()
                        .key(LISTENERS_KEY)
                        .title(LISTENERS_TITLE)
                        .sensitivity(SystemInfoSensitivity.RESTRICTED)
                        .items(listenerItems())
                        .build()
        );
    }

    private RabbitInfo describe(ConnectionFactory cf) {
        return RabbitInfo.builder()
                .host(cf.getHost())
                .port(cf.getPort())
                .vhost(cf.getVirtualHost())
                .username(cf.getUsername())
                .cdcQueue(cdcRabbitProps.queue())
                .cdcExchange(cdcRabbitProps.exchange())
                .build();
    }

    private List<SystemInfoItemVO> listenerItems() {
        var registry = rabbitListenerProvider.getIfAvailable();
        if (registry == null) {
            return List.of();
        }
        var ids = registry.getListenerContainerIds();
        var listeners = new TreeMap<String, String>();
        for (var id : ids) {
            var container = registry.getListenerContainer(id);
            if (container == null) {
                continue;
            }
            var description = describeListener(id, container);
            var queues = queueNames(container);
            if (queues.isEmpty()) {
                listeners.put(id, description);
                continue;
            }
            for (var queue : queues) {
                listeners.put(queue, description);
            }
        }
        var items = new ArrayList<SystemInfoItemVO>(listeners.size() + 1);
        items.add(SystemInfoItemVO.of(
                "listenerCount", ids.size(),
                SystemInfoValueType.NUMBER, SystemInfoSource.COMPUTED
        ));
        for (var entry : listeners.entrySet()) {
            items.add(SystemInfoItemVO.of(
                    entry.getKey(), entry.getValue(),
                    SystemInfoValueType.STRING, SystemInfoSource.COMPUTED
            ));
        }
        return items;
    }

    @SystemInfoCategory(key = KEY, title = TITLE, sensitivity = SystemInfoSensitivity.RESTRICTED)
    @lombok.Builder(
            builderClassName = "Builder"
    )
    public record RabbitInfo(
            String host,
            int port,
            String vhost,
            String username,
            String cdcQueue,
            String cdcExchange
    ) implements SystemInfoData {
    }
}
