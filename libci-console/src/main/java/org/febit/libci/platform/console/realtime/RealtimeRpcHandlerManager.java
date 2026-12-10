/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.realtime;

import org.febit.common.jsonrpc2.RpcHandlerManager;
import org.febit.common.jsonrpc2.RpcNotificationHandler;
import org.febit.common.jsonrpc2.RpcRequestHandler;
import org.febit.common.jsonrpc2.SimpleRpcHandlerManager;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import org.febit.libci.platform.console.realtime.handlers.RealtimeRpcHandler;

import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

import java.util.List;

@Slf4j
@Component
@lombok.RequiredArgsConstructor
public class RealtimeRpcHandlerManager implements RpcHandlerManager, InitializingBean {

    private final SimpleRpcHandlerManager delegated = SimpleRpcHandlerManager.create();

    private final ObjectProvider<RealtimeRpcHandler> services;

    @Override
    public void afterPropertiesSet() {
        services.orderedStream().forEach(service -> {
            log.info("[Realtime] Registering RPC handler service={}", service.getClass().getName());
            delegated.register(service);
        });
    }

    @Nullable
    @Override
    public RpcRequestHandler<?> forRequest(String method) {
        return delegated.forRequest(method);
    }

    @Override
    public List<RpcNotificationHandler> forNotification(String method) {
        return delegated.forNotification(method);
    }

}
