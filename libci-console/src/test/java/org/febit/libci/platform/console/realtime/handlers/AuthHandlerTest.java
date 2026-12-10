/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.realtime.handlers;

import org.febit.common.jsonrpc2.SimpleRpcHandlerManager;
import org.febit.common.jsonrpc2.exception.RpcErrorException;
import org.febit.common.jsonrpc2.internal.protocol.Request;
import org.febit.common.jsonrpc2.protocol.Id;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.socket.WebSocketSession;

import org.febit.libci.platform.common.auth.Auths;
import org.febit.libci.platform.common.auth.WebRequestAppAuthResolver;
import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.common.domain.auth.AppAuthImpl;
import org.febit.libci.platform.common.domain.auth.SubjectKind;
import org.febit.libci.platform.common.security.SecretString;
import org.febit.libci.platform.console.realtime.RealtimeRpcHandlerManager;
import org.febit.libci.platform.console.realtime.RealtimeSession;

import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AuthHandlerTest {

    private final WebSocketSession ws = mock(WebSocketSession.class);
    private final RealtimeSession session = new RealtimeSession(ws, mock(RealtimeRpcHandlerManager.class));

    private static AppAuth authOf(long id, Instant expireAt) {
        return AppAuthImpl.builder()
                .sid(id)
                .identifier("user:" + id)
                .kind(SubjectKind.USER)
                .expireAt(expireAt)
                .build();
    }

    private static WebRequestAppAuthResolver.StdTokenBased resolverOf(AppAuth auth) {
        return new WebRequestAppAuthResolver.StdTokenBased() {
            @Override
            public Optional<AppAuth> resolve(WebRequest request) {
                return Optional.of(auth);
            }

            @Override
            public Optional<AppAuth> resolve(@Nullable SecretString token) {
                return Optional.of(auth);
            }
        };
    }

    @BeforeEach
    void setUp() {
        when(ws.getId()).thenReturn("s1");
    }

    @Test
    void rpcFrameBindsTokenToSecretString() {
        var handler = new AuthHandler(List.of(resolverOf(authOf(7L, Instant.now().plusSeconds(60)))));
        var rpc = SimpleRpcHandlerManager.create().register(handler).forRequest("/v1/auth");
        assertNotNull(rpc);
        var request = new Request(Id.of(1L), "/v1/auth", Map.of("token", "Bearer t"));

        session.scoped(() -> assertEquals("ok", rpc.handle(request))).run();

        assertEquals(7L, session.accountId());
        assertTrue(session.isAuthenticated());
    }

    @Test
    void authenticatesSessionWithoutSubject() {
        var handler = new AuthHandler(List.of(resolverOf(authOf(7L, Instant.now().plusSeconds(60)))));

        session.scoped(() -> assertEquals("ok", handler.auth(SecretString.of("Bearer t")))).run();

        assertEquals(7L, session.accountId());
        assertTrue(session.isAuthenticated());
    }

    @Test
    void reauthenticateRefreshesSessionExpiry() {
        session.authenticate(authOf(7L, Instant.now().plusSeconds(60)));
        var renewed = authOf(7L, Instant.now().plusSeconds(3600));

        session.scoped(() -> assertEquals("ok", new AuthHandler(List.of(resolverOf(renewed))).auth(SecretString.of("Bearer t")))).run();

        assertFalse(session.isExpired());
        assertTrue(session.expireAt().isAfter(Instant.now().plusSeconds(3000)));
    }

    /**
     * Machine sids live in their own id space, so a session opened by one would read another account's roles.
     */
    @Test
    void rejectsMachineSubject() {
        var handler = new AuthHandler(List.of(resolverOf(AppAuthImpl.ofRunner(7L))));

        var ex = assertThrows(RpcErrorException.class,
                () -> session.scoped(() -> handler.auth(SecretString.of("Bearer t"))).run());
        assertTrue(ex.getMessage().contains("Invalid token"));
        assertFalse(session.isAuthenticated());
    }

    @Test
    void rejectsAnonymousSubject() {
        var handler = new AuthHandler(List.of(resolverOf(Auths.ANONYMOUS)));

        var ex = assertThrows(RpcErrorException.class,
                () -> session.scoped(() -> handler.auth(SecretString.of("Bearer t"))).run());
        assertTrue(ex.getMessage().contains("Invalid token"));
        assertFalse(session.isAuthenticated());
    }

    @Test
    void rejectsSubjectSwitchToPreventSubscriptionLeak() {
        session.authenticate(authOf(7L, Instant.now().plusSeconds(60)));
        var handler = new AuthHandler(List.of(resolverOf(authOf(8L, Instant.now().plusSeconds(60)))));

        var ex = assertThrows(RpcErrorException.class,
                () -> session.scoped(() -> handler.auth(SecretString.of("Bearer t"))).run());
        assertTrue(ex.getMessage().contains("Token subject mismatch"));
        assertEquals(7L, session.accountId());
    }
}
