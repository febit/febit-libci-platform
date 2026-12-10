/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.realtime;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.SmartLifecycle;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.WebSocketSession;

import org.febit.libci.platform.common.app.AppLifecyclePhases;
import org.febit.libci.platform.console.realtime.model.SubscriptionKey;
import org.febit.libci.platform.console.realtime.model.SubscriptionType;
import org.febit.libci.platform.console.realtime.remote.SystemNotifier;

import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import static org.febit.lang.util.Defaults.nvl;

@Slf4j
@Component
@lombok.RequiredArgsConstructor
public class RealtimeSessionManager implements SmartLifecycle {

    public static final int MAX_SUBSCRIPTIONS_PER_SESSION = 200;
    private final ConcurrentHashMap<String, RealtimeSession> sessions = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<SubscriptionKey, Set<RealtimeSession>> subscribers = new ConcurrentHashMap<>();
    private final ObjectProvider<RealtimeRpcHandlerManager> rpcHandlerManager;
    private volatile boolean running = true;

    private static long pipelineIdOf(SubscriptionType type, Object resourceId) {
        if (type != SubscriptionType.PIPELINE_STATE) {
            throw new IllegalArgumentException("Unsupported subscription type: " + type);
        }
        if (!(resourceId instanceof Number number)) {
            throw new IllegalArgumentException("Pipeline resource id must be a number: " + resourceId);
        }
        return number.longValue();
    }

    @Override
    public void start() {
    }

    @Override
    public void stop() {
        running = false;
        // Announce first, then close with 1001: the client must reconnect instead of backing off.
        for (var session : List.copyOf(sessions.values())) {
            try {
                session.channel()
                        .remote(SystemNotifier.class)
                        .unavailable();
            } catch (RuntimeException e) {
                log.warn("[Realtime] Failed to send unavailable notification sessionId={}", session.sessionId(), e);
            }
            session.closeGoingAway();
        }
        sessions.clear();
        subscribers.clear();
    }

    @Override
    public boolean isRunning() {
        return running;
    }

    @Override
    public int getPhase() {
        return AppLifecyclePhases.REALTIME_SHUTDOWN;
    }

    public void register(WebSocketSession ws) {
        if (!running) {
            try {
                ws.close(CloseStatus.GOING_AWAY);
            } catch (IOException e) {
                log.warn("[Realtime] Failed to close incoming session during shutdown sessionId={}", ws.getId(), e);
            }
            return;
        }
        var session = new RealtimeSession(ws, rpcHandlerManager.getObject());
        var prev = sessions.putIfAbsent(session.sessionId(), session);
        if (prev != null) {
            log.warn("[Realtime] Duplicate session rejected, existing kept sessionId={}", session.sessionId());
        }
        if (!running) {
            // Inserted after drain began: reclaim immediately, stop()'s snapshot walk already passed.
            sessions.remove(session.sessionId());
            session.closeGoingAway();
            return;
        }
        log.debug("[Realtime] Session registered sessionId={}, active={}", session.sessionId(), sessions.size());
    }

    public int subscribe(String sessionId, SubscriptionType type, Object resourceId) {
        var session = sessions.get(sessionId);
        if (session == null) {
            log.debug("[Realtime] Subscribe skipped, session not found sessionId={}", sessionId);
            return 0;
        }
        if (!session.subscribePipeline(pipelineIdOf(type, resourceId))) {
            return session.subscriptionCount();
        }
        var key = new SubscriptionKey(type, resourceId);
        if (!addSubscriber(key, session)) {
            session.unsubscribePipeline(pipelineIdOf(type, resourceId));
            log.warn("[Realtime] Subscribe rolled back, session gone sessionId={}, key={}", sessionId, key);
            return 0;
        }
        log.debug(
                "[Realtime] Subscribed sessionId={}, key={}, count={}",
                sessionId, key, session.subscriptionCount()
        );
        return session.subscriptionCount();
    }

    public int unsubscribe(String sessionId, SubscriptionType type, Object resourceId) {
        var session = sessions.get(sessionId);
        if (session == null) {
            log.debug("[Realtime] Unsubscribe skipped, session not found sessionId={}", sessionId);
            return 0;
        }
        var key = new SubscriptionKey(type, resourceId);
        if (session.unsubscribePipeline(pipelineIdOf(type, resourceId))) {
            log.debug(
                    "[Realtime] Unsubscribed sessionId={}, key={}, count={}",
                    sessionId, key, session.subscriptionCount()
            );
        }
        removeSubscriber(key, session);
        return session.subscriptionCount();
    }

    public void disconnect(String sessionId) {
        var session = sessions.remove(sessionId);
        if (session == null) {
            return;
        }
        int subscribed = session.subscriptionCount();
        for (var pipelineId : session.subscribedPipelines()) {
            removeSubscriber(new SubscriptionKey(SubscriptionType.PIPELINE_STATE, pipelineId), session);
        }
        session.close();
        log.info(
                "[Realtime] Session removed sessionId={}, subscriptions={}, active={}",
                sessionId, subscribed, sessions.size()
        );
    }

    /**
     * Must share the bucket lock with {@link #removeSubscriber}, or the add lands in a detached set and pushes silently
     * stop.
     */
    private boolean addSubscriber(SubscriptionKey key, RealtimeSession session) {
        subscribers.compute(key, (ignored, set) -> {
            if (sessions.get(session.sessionId()) != session) {
                return set;
            }
            var next = nvl(set, () -> ConcurrentHashMap.<RealtimeSession>newKeySet());
            next.add(session);
            return next;
        });
        var current = subscribers.get(key);
        return current != null && current.contains(session);
    }

    /**
     * Same bucket lock as {@link #addSubscriber}: remove/check/delete would drop a concurrent fresh registration.
     */
    private void removeSubscriber(SubscriptionKey key, RealtimeSession session) {
        subscribers.computeIfPresent(key, (ignored, set) -> {
            set.remove(session);
            return set.isEmpty() ? null : set;
        });
    }

    public RealtimeSession require(String sessionId) {
        var session = sessions.get(sessionId);
        if (session == null) {
            throw new IllegalArgumentException("Session not found: " + sessionId);
        }
        return session;
    }

    @Nullable
    public RealtimeSession find(String sessionId) {
        return sessions.get(sessionId);
    }

    public int subscriptionCountOf(String sessionId) {
        var session = sessions.get(sessionId);
        return session == null ? 0 : session.subscriptionCount();
    }

    public List<RealtimeSession> findSubscribers(SubscriptionType type, Object resourceId) {
        var set = subscribers.get(new SubscriptionKey(type, resourceId));
        if (set == null || set.isEmpty()) {
            return List.of();
        }
        return new ArrayList<>(set);
    }

    public int activeConnectionCount() {
        return sessions.size();
    }

    public int totalSubscriptionCount() {
        int total = 0;
        for (var session : sessions.values()) {
            total += session.subscriptionCount();
        }
        return total;
    }

    public Map<String, Object> debugSnapshot() {
        return Map.of(
                "connections", sessions.size(),
                "subscriptions", totalSubscriptionCount(),
                "topics", subscribers.size()
        );
    }
}
