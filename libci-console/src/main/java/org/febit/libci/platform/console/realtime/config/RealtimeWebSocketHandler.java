/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.realtime.config;

import org.febit.common.jsonrpc2.protocol.IRpcMessage;
import org.febit.lang.jackson.JacksonUtils;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import org.febit.libci.platform.console.realtime.RealtimeSessionManager;
import org.febit.libci.platform.console.realtime.handlers.RealtimeRpcErrors;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@lombok.RequiredArgsConstructor
public class RealtimeWebSocketHandler extends TextWebSocketHandler {

    private final RealtimeSessionManager sessions;

    public static void send(WebSocketSession ws, IRpcMessage msg) {
        if (!ws.isOpen()) {
            log.debug("[Realtime] Message dropped: session closed sessionId={}", ws.getId());
            return;
        }
        try {
            ws.sendMessage(new TextMessage(JacksonUtils.jsonify(msg)));
        } catch (Exception e) {
            log.error("[Realtime] Failed to send message sessionId={}", ws.getId(), e);
        }
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        sessions.register(session);
        log.info(
                "[Realtime] Connected sessionId={}, remote={}, active={}",
                session.getId(), session.getRemoteAddress(), sessions.activeConnectionCount()
        );
    }

    @Override
    protected void handleTextMessage(WebSocketSession ws, TextMessage message) {
        IRpcMessage msg;
        try {
            msg = JacksonUtils.parse(message.getPayload(), IRpcMessage.class);
        } catch (Exception e) {
            log.warn(
                    "[Realtime] Failed to parse message sessionId={}, len={}",
                    ws.getId(), message.getPayload().length(), e
            );
            send(ws, RealtimeRpcErrors.INVALID_MESSAGE_FMT.toNotification());
            return;
        }
        if (msg == null) {
            log.debug("[Realtime] Empty message sessionId={}", ws.getId());
            send(ws, RealtimeRpcErrors.INVALID_MESSAGE_FMT.toNotification());
            return;
        }

        var session = sessions.find(ws.getId());
        if (session == null) {
            log.debug("[Realtime] Message dropped: session not found sessionId={}", ws.getId());
            return;
        }
        if (session.isExpired()) {
            log.info("[Realtime] Session expired, closing sessionId={}", session.sessionId());
            session.close(CloseStatus.POLICY_VIOLATION);
            return;
        }
        session.channel().handle(msg);
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) {
        log.error("[Realtime] Transport error sessionId={}", session.getId(), exception);
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        sessions.disconnect(session.getId());
        log.info(
                "[Realtime] Disconnected sessionId={}, status={}, active={}",
                session.getId(), status, sessions.activeConnectionCount()
        );
    }
}
