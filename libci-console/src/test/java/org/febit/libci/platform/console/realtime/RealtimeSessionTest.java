/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.realtime;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.common.domain.auth.AppAuthImpl;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

class RealtimeSessionTest {

    private final RealtimeSession session =
            new RealtimeSession(new FakeWebSocketSession("s1"), FakeWebSocketSession.mockHandlerManager());

    private static AppAuth authOf(long id) {
        return AppAuthImpl.ofRunner(id);
    }

    @Test
    void aggregatesConnectionIdentity() {
        assertEquals("s1", session.sessionId());
        assertNull(session.accountId());
        assertEquals("s1", session.ws().getId());
    }

    @Test
    void authenticateAssignsIdentity() {
        assertFalse(session.isAuthenticated());
        session.authenticate(authOf(42L));
        assertTrue(session.isAuthenticated());
        assertEquals(42L, session.accountId());
    }

    @Test
    void authenticateRecordsCredentialExpiry() {
        var expireAt = Instant.now().plusSeconds(60);
        session.authenticate(AppAuthImpl.ofRunner(42L, b -> b.expireAt(expireAt)));

        assertEquals(expireAt, session.expireAt());
        assertFalse(session.isExpired());
        assertTrue(session.isAuthenticated());
    }

    @Test
    void expiredSessionIsNoLongerAuthenticated() {
        session.authenticate(AppAuthImpl.ofRunner(42L, b -> b.expireAt(Instant.now().minusSeconds(1))));

        assertTrue(session.isExpired());
        assertFalse(session.isAuthenticated());
        assertNull(session.auth());
        assertNull(session.accountId());
    }

    @Test
    void reauthenticateRefreshesExpiry() {
        session.authenticate(AppAuthImpl.ofRunner(42L, b -> b.expireAt(Instant.now().minusSeconds(1))));

        session.authenticate(AppAuthImpl.ofRunner(42L, b -> b.expireAt(Instant.now().plusSeconds(60))));

        assertFalse(session.isExpired());
        assertTrue(session.isAuthenticated());
        assertEquals(42L, session.accountId());
    }

    @Test
    void authenticateWithoutExpiryNeverExpires() {
        session.authenticate(authOf(42L));

        assertNull(session.expireAt());
        assertFalse(session.isExpired());
        assertTrue(session.isAuthenticated());
    }

    @Test
    void subscribeIsIdempotentSet() {
        assertTrue(session.subscribePipeline(1L));
        assertFalse(session.subscribePipeline(1L));
        assertTrue(session.subscribePipeline(2L));

        assertEquals(2, session.subscriptionCount());
    }

    @Test
    void unsubscribeRemovesOnlyMatchingPipeline() {
        session.subscribePipeline(1L);
        session.subscribePipeline(2L);

        assertTrue(session.unsubscribePipeline(1L));
        assertEquals(1, session.subscriptionCount());

        assertFalse(session.unsubscribePipeline(9L));
        assertTrue(session.unsubscribePipeline(2L));
        assertThat(session.subscriptionCount()).isZero();
    }

    @Test
    void subscriptionViewIsUnmodifiable() {
        session.subscribePipeline(1L);
        assertThat(session.subscribedPipelines()).containsExactly(1L);
        assertThrows(UnsupportedOperationException.class, () -> session.subscribedPipelines().clear());
    }

    @Test
    void closeClosesUnderlyingSocket() {
        var ws = new FakeWebSocketSession("s1");
        var session = new RealtimeSession(ws, FakeWebSocketSession.mockHandlerManager());
        assertTrue(ws.isOpen());

        session.close();
        assertFalse(ws.isOpen());

        session.close();
    }
}
