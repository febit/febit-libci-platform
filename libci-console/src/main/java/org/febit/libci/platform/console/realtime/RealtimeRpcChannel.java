/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.realtime;

import org.febit.common.jsonrpc2.DefaultRpcExecutor;
import org.febit.common.jsonrpc2.RpcChannel;
import org.febit.common.jsonrpc2.RpcChannelImpl;
import org.febit.common.jsonrpc2.RpcHandlerManager;
import org.febit.common.jsonrpc2.RpcNotificationHandler;
import org.febit.common.jsonrpc2.RpcRequestHandler;
import org.febit.common.jsonrpc2.protocol.IRpcMessage;
import org.febit.common.jsonrpc2.protocol.IRpcResponse;
import org.febit.common.jsonrpc2.protocol.Id;
import org.springframework.web.socket.CloseStatus;

import org.febit.libci.platform.common.util.LocalScope;
import org.febit.libci.platform.console.realtime.config.RealtimeWebSocketHandler;
import org.febit.libci.platform.console.realtime.remote.RealtimeRemoteApi;

import lombok.experimental.UtilityClass;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

public class RealtimeRpcChannel {

    /**
     * Binds an armed disposition to this request, so it cannot fire on another in-flight request's reply.
     */
    private static final LocalScope<Id> REQUEST = new LocalScope<>();
    private final RealtimeSession session;
    private final RpcChannel channel;
    private final Map<Class<?>, Object> remoteApiCache = new ConcurrentHashMap<>();
    private volatile @Nullable PendingClose pendingClose;

    private RealtimeRpcChannel(RealtimeSession session, RpcHandlerManager handlers) {
        this.session = session;
        this.channel = RpcChannelImpl.builder()
                .executor(DefaultRpcExecutor.create(session.scoped(ExecutorHolder.EXECUTOR)))
                .poster(this::post)
                .handlers(bindRequestContext(handlers))
                .build();
    }

    private static RpcHandlerManager bindRequestContext(RpcHandlerManager handlers) {
        return new RpcHandlerManager() {
            @Override
            public @Nullable RpcRequestHandler<?> forRequest(String method) {
                var handler = handlers.forRequest(method);
                return handler == null ? null : bound(handler);
            }

            @Override
            public List<RpcNotificationHandler> forNotification(String method) {
                return handlers.forNotification(method);
            }
        };
    }

    private static <T> RpcRequestHandler<T> bound(RpcRequestHandler<T> handler) {
        return request -> REQUEST.call(request.id(), () -> handler.handle(request));
    }

    public static RealtimeRpcChannel create(RealtimeSession session, RpcHandlerManager handlers) {
        return new RealtimeRpcChannel(session, handlers);
    }

    private static boolean isClosingReply(PendingClose pending, IRpcMessage outcoming) {
        if (!(outcoming instanceof IRpcResponse<?> response) || !response.hasError()) {
            return false;
        }
        return pending.requestId() == null || pending.requestId().equals(response.id());
    }

    public void handle(IRpcMessage incoming) {
        channel.handle(incoming);
    }

    @SuppressWarnings("unchecked")
    public <T extends RealtimeRemoteApi> T remote(Class<T> type) {
        return (T) remoteApiCache.computeIfAbsent(type, channel::remoteApi);
    }

    /** Completed only by an error reply. */
    public void closeAfterReply(CloseStatus status) {
        this.pendingClose = new PendingClose(REQUEST.get().orElse(null), status);
    }

    private void post(IRpcMessage outcoming) {
        RealtimeWebSocketHandler.send(session.ws(), outcoming);
        var pending = pendingClose;
        if (pending == null || !isClosingReply(pending, outcoming)) {
            return;
        }
        pendingClose = null;
        session.close(pending.status());
    }

    private record PendingClose(@Nullable Id requestId, CloseStatus status) {
    }

    @UtilityClass
    private static class ExecutorHolder {
        static final Executor EXECUTOR = Executors.newThreadPerTaskExecutor(
                Thread.ofVirtual()
                        .name("realtime-rpc")
                        .factory()
        );
    }
}
