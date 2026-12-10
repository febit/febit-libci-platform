/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.realtime;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpHeaders;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.WebSocketExtension;
import org.springframework.web.socket.WebSocketMessage;
import org.springframework.web.socket.WebSocketSession;

import org.jspecify.annotations.NullMarked;

import java.net.InetSocketAddress;
import java.net.URI;
import java.security.Principal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.febit.libci.platform.test.mock.GenericMocks.mockProvider;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@NullMarked
class FakeWebSocketSession implements WebSocketSession {

    private final String id;
    private final Map<String, Object> attributes = new HashMap<>();
    private final List<String> sentMessages = new ArrayList<>();
    private boolean open = true;
    private CloseStatus lastCloseStatus;

    FakeWebSocketSession(String id) {
        this.id = id;
    }

    static RealtimeSessionManager newManager() {
        return new RealtimeSessionManager(handlerManagerProvider());
    }

    static RealtimeRpcHandlerManager mockHandlerManager() {
        return mock(RealtimeRpcHandlerManager.class);
    }

    private static ObjectProvider<RealtimeRpcHandlerManager> handlerManagerProvider() {
        var provider = mockProvider(RealtimeRpcHandlerManager.class);
        when(provider.getObject()).thenReturn(mockHandlerManager());
        return provider;
    }

    List<String> sentMessages() {
        return Collections.unmodifiableList(sentMessages);
    }

    CloseStatus lastCloseStatus() {
        return lastCloseStatus;
    }

    @Override
    public String getId() {
        return id;
    }

    @Override
    public URI getUri() {
        return null;
    }

    @Override
    public HttpHeaders getHandshakeHeaders() {
        return new HttpHeaders();
    }

    @Override
    public Map<String, Object> getAttributes() {
        return attributes;
    }

    @Override
    public Principal getPrincipal() {
        return null;
    }

    @Override
    public InetSocketAddress getLocalAddress() {
        return null;
    }

    @Override
    public InetSocketAddress getRemoteAddress() {
        return null;
    }

    @Override
    public String getAcceptedProtocol() {
        return null;
    }

    @Override
    public void setTextMessageSizeLimit(int messageSizeLimit) {
    }

    @Override
    public int getTextMessageSizeLimit() {
        return 0;
    }

    @Override
    public void setBinaryMessageSizeLimit(int messageSizeLimit) {
    }

    @Override
    public int getBinaryMessageSizeLimit() {
        return 0;
    }

    @Override
    public List<WebSocketExtension> getExtensions() {
        return List.of();
    }

    @Override
    public void sendMessage(WebSocketMessage<?> message) {
        sentMessages.add(message.getPayload().toString());
    }

    @Override
    public boolean isOpen() {
        return open;
    }

    @Override
    public void close() {
        open = false;
    }

    @Override
    public void close(CloseStatus status) {
        lastCloseStatus = status;
        open = false;
    }
}
