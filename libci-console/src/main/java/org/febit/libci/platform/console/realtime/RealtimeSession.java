/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.realtime;

import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.WebSocketSession;

import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.common.util.LocalScope;

import lombok.experimental.Accessors;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.time.Instant;
import java.util.Collections;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicLong;

@Slf4j
@Accessors(fluent = true)
public class RealtimeSession {

    private static final LocalScope<RealtimeSession> LOCAL = new LocalScope<>();
    private static final AtomicLong SEQUENCE = new AtomicLong();

    @lombok.Getter
    private final WebSocketSession ws;
    @lombok.Getter
    private final RealtimeRpcChannel channel;

    @lombok.Getter
    private final long seq = SEQUENCE.incrementAndGet();
    private final Set<Long> subscribedPipelines = ConcurrentHashMap.newKeySet();

    private volatile @Nullable SessionAuth state;

    public RealtimeSession(WebSocketSession ws, RealtimeRpcHandlerManager handlers) {
        this.ws = ws;
        this.channel = RealtimeRpcChannel.create(this, handlers);
    }

    public static RealtimeSession requireLocal() {
        return LOCAL.require();
    }

    public Executor scoped(Executor executor) {
        return command -> executor.execute(scoped(command));
    }

    public Runnable scoped(Runnable runnable) {
        return LOCAL.wrap(this, runnable);
    }

    /**
     * Current subject, or {@code null} once expired: an expired session must not serve further requests.
     */
    public @Nullable AppAuth auth() {
        var current = state;
        return current == null || expired(current.expireAt()) ? null : current.auth();
    }

    public @Nullable Instant expireAt() {
        var current = state;
        return current == null ? null : current.expireAt();
    }

    public boolean isExpired() {
        var current = state;
        return current != null && expired(current.expireAt());
    }

    public boolean isAuthenticated() {
        var current = state;
        return current != null && !expired(current.expireAt());
    }

    public void authenticate(AppAuth auth) {
        this.state = new SessionAuth(auth, auth.expireAt());
    }

    private static boolean expired(@Nullable Instant expireAt) {
        return expireAt != null && !Instant.now().isBefore(expireAt);
    }

    @Nullable
    public Long accountId() {
        var current = auth();
        return current == null ? null : current.sid();
    }

    public String sessionId() {
        return ws.getId();
    }

    public boolean subscribePipeline(long pipelineId) {
        return subscribedPipelines.add(pipelineId);
    }

    public boolean unsubscribePipeline(long pipelineId) {
        return subscribedPipelines.remove(pipelineId);
    }

    public int subscriptionCount() {
        return subscribedPipelines.size();
    }

    public Set<Long> subscribedPipelines() {
        return Collections.unmodifiableSet(subscribedPipelines);
    }

    /** Cleanup close of an already detached session: the peer never observes this status. */
    public void close() {
        close(CloseStatus.SESSION_NOT_RELIABLE);
    }

    /**
     * 1001 GOING_AWAY: the client must reconnect instead of backing off.
     */
    public void closeGoingAway() {
        close(CloseStatus.GOING_AWAY);
    }

    public void close(CloseStatus status) {
        try {
            if (ws.isOpen()) {
                ws.close(status);
            }
        } catch (IOException e) {
            log.warn("[Realtime] Failed to close session sessionId={} status={}", sessionId(), status, e);
        }
    }

    private record SessionAuth(AppAuth auth, @Nullable Instant expireAt) {
    }
}
