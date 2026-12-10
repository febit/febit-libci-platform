/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.realtime;

import org.junit.jupiter.api.Test;
import org.springframework.web.socket.CloseStatus;

import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.common.domain.auth.AppAuthImpl;
import org.febit.libci.platform.console.realtime.model.SubscriptionType;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

class RealtimeSessionManagerTest {

    private final RealtimeSessionManager manager = FakeWebSocketSession.newManager();

    private FakeWebSocketSession connect(String sessionId, Long accountId) {
        var ws = new FakeWebSocketSession(sessionId);
        manager.register(ws);
        if (accountId != null) {
            AppAuth auth = AppAuthImpl.ofRunner(accountId);
            manager.require(sessionId).authenticate(auth);
        }
        return ws;
    }

    private void subscribe(String sessionId, SubscriptionType type, long resourceId) {
        manager.subscribe(sessionId, type, resourceId);
    }

    @Test
    void subscribeRegistersTopicIndexAndCountsPerSession() {
        connect("s1", 1L);
        connect("s2", 2L);

        subscribe("s1", SubscriptionType.PIPELINE_STATE, 1);
        subscribe("s1", SubscriptionType.PIPELINE_STATE, 2);
        subscribe("s2", SubscriptionType.PIPELINE_STATE, 1);

        assertEquals(2, manager.subscriptionCountOf("s1"));
        assertEquals(1, manager.subscriptionCountOf("s2"));
        assertEquals(3, manager.totalSubscriptionCount());
    }

    @Test
    void duplicateSubscribeIsIdempotent() {
        connect("s1", 1L);
        subscribe("s1", SubscriptionType.PIPELINE_STATE, 1);
        subscribe("s1", SubscriptionType.PIPELINE_STATE, 1);

        assertEquals(1, manager.subscriptionCountOf("s1"));
        assertThat(manager.findSubscribers(SubscriptionType.PIPELINE_STATE, 1)).hasSize(1);
    }

    @Test
    void findSubscribersRoutesByTopic() {
        connect("s1", 1L);
        connect("s2", 2L);
        subscribe("s1", SubscriptionType.PIPELINE_STATE, 1);
        subscribe("s2", SubscriptionType.PIPELINE_STATE, 1);

        var subscribers = manager.findSubscribers(SubscriptionType.PIPELINE_STATE, 1);
        assertThat(subscribers).extracting(RealtimeSession::sessionId)
                .containsExactlyInAnyOrder("s1", "s2");
        assertThat(manager.findSubscribers(SubscriptionType.PIPELINE_STATE, 999)).isEmpty();
    }

    @Test
    void unsubscribeRemovesFromTopicIndex() {
        connect("s1", 1L);
        connect("s2", 2L);
        subscribe("s1", SubscriptionType.PIPELINE_STATE, 1);
        subscribe("s2", SubscriptionType.PIPELINE_STATE, 1);

        manager.unsubscribe("s1", SubscriptionType.PIPELINE_STATE, 1);

        assertThat(manager.subscriptionCountOf("s1")).isZero();
        assertThat(manager.findSubscribers(SubscriptionType.PIPELINE_STATE, 1))
                .extracting(RealtimeSession::sessionId)
                .containsExactly("s2");
    }

    @Test
    void disconnectCleansAllSubscriptionsFromTopicIndex() {
        connect("s1", 1L);
        connect("s2", 2L);
        subscribe("s1", SubscriptionType.PIPELINE_STATE, 1);
        subscribe("s1", SubscriptionType.PIPELINE_STATE, 2);
        subscribe("s2", SubscriptionType.PIPELINE_STATE, 1);

        manager.disconnect("s1");

        assertThat(manager.subscriptionCountOf("s1")).isZero();
        assertThat(manager.findSubscribers(SubscriptionType.PIPELINE_STATE, 1))
                .extracting(RealtimeSession::sessionId)
                .containsExactly("s2");
        assertThat(manager.findSubscribers(SubscriptionType.PIPELINE_STATE, 2)).isEmpty();
        assertEquals(1, manager.activeConnectionCount());
    }

    @Test
    void disconnectClosesUnderlyingSocket() {
        var ws = connect("s1", 1L);
        assertTrue(ws.isOpen());

        manager.disconnect("s1");
        assertFalse(ws.isOpen());
    }

    @Test
    void disconnectOnUnknownSessionIsNoOp() {
        manager.disconnect("ghost");
        assertThat(manager.activeConnectionCount()).isZero();
    }

    @Test
    void debugSnapshotReportsState() {
        connect("s1", 1L);
        subscribe("s1", SubscriptionType.PIPELINE_STATE, 1);

        var snap = manager.debugSnapshot();
        assertThat(snap).containsEntry("connections", 1)
                .containsEntry("subscriptions", 1)
                .containsEntry("topics", 1);
    }

    @Test
    void stopNotifiesUnavailableAndClosesAllSessionsWithGoingAway() {
        var ws1 = connect("s1", 1L);
        var ws2 = connect("s2", 2L);

        manager.stop();

        assertFalse(manager.isRunning());
        assertThat(manager.activeConnectionCount()).isZero();
        assertFalse(ws1.isOpen());
        assertFalse(ws2.isOpen());
        assertEquals(CloseStatus.GOING_AWAY, ws1.lastCloseStatus());
        assertEquals(CloseStatus.GOING_AWAY, ws2.lastCloseStatus());
        assertThat(ws1.sentMessages()).anyMatch(s -> s.contains("/v1/notification/system/unavailable"));
        assertThat(ws2.sentMessages()).anyMatch(s -> s.contains("/v1/notification/system/unavailable"));
    }

    @Test
    void registerDuringShutdownRejectsWithGoingAway() {
        manager.stop();

        var late = new FakeWebSocketSession("late");
        manager.register(late);

        assertFalse(late.isOpen());
        assertEquals(CloseStatus.GOING_AWAY, late.lastCloseStatus());
        assertThat(manager.activeConnectionCount()).isZero();
    }
}
