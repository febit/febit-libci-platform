/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.realtime;

import org.febit.common.jsonrpc2.RpcRequestHandler;
import org.febit.common.jsonrpc2.internal.protocol.Request;
import org.febit.common.jsonrpc2.protocol.Id;
import org.junit.jupiter.api.Test;
import org.springframework.web.socket.CloseStatus;

import org.febit.libci.platform.console.realtime.handlers.RealtimeRpcErrors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;

class RealtimeRpcChannelTest {

    private static RealtimeRpcHandlerManager handlerManagerOf(RpcRequestHandler<?> handler) {
        var manager = mock(RealtimeRpcHandlerManager.class);
        doReturn(handler).when(manager).forRequest(any());
        return manager;
    }

    private static Request request(long id) {
        return new Request(Id.of(id), "/v1/auth", null);
    }

    private static void awaitClosed(FakeWebSocketSession ws) throws InterruptedException {
        for (var i = 0; i < 200 && ws.isOpen(); i++) {
            Thread.sleep(5);
        }
    }

    private static void awaitSent(FakeWebSocketSession ws) throws InterruptedException {
        awaitSent(ws, 1);
    }

    private static void awaitSent(FakeWebSocketSession ws, int count) throws InterruptedException {
        for (var i = 0; i < 200 && ws.sentMessages().size() < count; i++) {
            Thread.sleep(5);
        }
    }

    @Test
    void closeAfterReplyClosesOnlyAfterErrorReply() throws InterruptedException {
        var ws = new FakeWebSocketSession("s1");
        var rejecting = (RpcRequestHandler<Object>) request -> {
            throw RealtimeRpcErrors.REALTIME_UNAUTHORIZED.toException("Invalid token");
        };
        var session = new RealtimeSession(ws, handlerManagerOf(rejecting));
        var channel = session.channel();

        channel.closeAfterReply(CloseStatus.POLICY_VIOLATION);
        channel.handle(request(1));
        awaitClosed(ws);

        assertFalse(ws.isOpen());
        assertEquals(CloseStatus.POLICY_VIOLATION, ws.lastCloseStatus());
        assertThat(ws.sentMessages()).hasSize(1);
        assertThat(ws.sentMessages().getFirst()).contains("\"error\"").contains("401");
    }

    @Test
    void successReplyDoesNotCloseSession() throws InterruptedException {
        var ws = new FakeWebSocketSession("s1");
        var accepting = (RpcRequestHandler<Object>) request -> "ok";
        var session = new RealtimeSession(ws, handlerManagerOf(accepting));
        var channel = session.channel();

        channel.closeAfterReply(CloseStatus.POLICY_VIOLATION);
        channel.handle(request(2));
        awaitSent(ws);
        Thread.sleep(100);

        assertTrue(ws.isOpen());
        assertThat(ws.sentMessages().getFirst()).contains("\"result\"");
    }

    @Test
    void closeAfterReplyInsideHandlerClosesOnOwnErrorReply() throws InterruptedException {
        var ws = new FakeWebSocketSession("s1");
        var channels = new RealtimeRpcChannel[1];
        var rejecting = (RpcRequestHandler<Object>) request -> {
            channels[0].closeAfterReply(CloseStatus.POLICY_VIOLATION);
            throw RealtimeRpcErrors.REALTIME_UNAUTHORIZED.toException("Invalid token");
        };
        var session = new RealtimeSession(ws, handlerManagerOf(rejecting));
        channels[0] = session.channel();

        channels[0].handle(request(1));
        awaitClosed(ws);

        assertFalse(ws.isOpen());
        assertEquals(CloseStatus.POLICY_VIOLATION, ws.lastCloseStatus());
        assertThat(ws.sentMessages()).hasSize(1);
        assertThat(ws.sentMessages().getFirst()).contains("\"error\"").contains("401");
    }

    @Test
    void leftoverDispositionDoesNotCloseAnotherRequestsReply() throws InterruptedException {
        var ws = new FakeWebSocketSession("s1");
        var channels = new RealtimeRpcChannel[1];
        var handler = (RpcRequestHandler<Object>) request -> {
            if (Id.of(1L).equals(request.id())) {
                channels[0].closeAfterReply(CloseStatus.POLICY_VIOLATION);
                return "ok";
            }
            throw RealtimeRpcErrors.REALTIME_UNAUTHORIZED.toException("Invalid token");
        };
        var session = new RealtimeSession(ws, handlerManagerOf(handler));
        channels[0] = session.channel();

        channels[0].handle(request(1));
        awaitSent(ws);
        channels[0].handle(request(2));
        awaitSent(ws, 2);
        Thread.sleep(100);

        assertTrue(ws.isOpen());
        assertThat(ws.sentMessages()).hasSize(2);
        assertThat(ws.sentMessages().getLast()).contains("\"error\"").contains("401");
    }
}
