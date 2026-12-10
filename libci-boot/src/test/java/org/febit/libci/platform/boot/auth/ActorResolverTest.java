/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.boot.auth;

import org.febit.boot.auth.DelegateAuthSubject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import org.febit.libci.platform.common.auth.Auths;
import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.common.domain.auth.AppAuthImpl;
import org.febit.libci.platform.common.domain.auth.AuthAttrs;
import org.febit.libci.platform.common.domain.auth.SubjectKind;
import org.febit.libci.platform.common.domain.operation.Actor;
import org.febit.libci.platform.common.domain.operation.ActorImpl;
import org.febit.libci.platform.common.domain.operation.ActorType;
import org.febit.libci.platform.common.domain.operation.Actors;
import org.febit.libci.platform.common.web.ActorKeys;
import org.febit.libci.platform.common.web.ClientIpResolver;

import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.List;

import static org.febit.libci.platform.test.mock.GenericMocks.mockProvider;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.when;

class ActorResolverTest {

    private final ObjectProvider<AppAuth> authProvider = mockProvider(AppAuth.class);

    private final ClientIpResolver clientIp = ClientIpResolver.of(
            List.of("10.0.0.0/8"), ClientIpResolver.DEFAULT_HEADER);

    private final ActorResolver resolver = new ActorResolver(authProvider, clientIp);

    @AfterEach
    void resetRequestAttributes() {
        RequestContextHolder.resetRequestAttributes();
    }

    private void authOf(@Nullable AppAuth auth) {
        when(authProvider.getIfAvailable()).thenReturn(auth);
    }

    private static AppAuth user(long sid) {
        return AppAuthImpl.builder()
                .sid(sid)
                .kind(SubjectKind.USER)
                .identifier("user:" + sid)
                .build();
    }

    private static Actor actor(ActorType type, String identifier) {
        return new ActorImpl(type, identifier, null);
    }

    @Test
    void resolve_takesTheAuthenticatedAccountAndTheRequestIp() {
        authOf(user(7L));
        bindRequest("10.1.2.3", "203.0.113.7", null);

        var actor = resolver.resolve();

        assertEquals(ActorType.USER, actor.type());
        assertEquals(7L, actor.accountId());
        assertEquals("203.0.113.7", actor.sourceIp());
    }

    @Test
    void resolve_withoutRequestScopeLeavesTheIpEmpty() {
        authOf(user(7L));

        assertNull(resolver.resolve().sourceIp());
    }

    @Test
    void resolve_givesTheHopIpToAMachineType() {
        authOf(AppAuthImpl.ofBot(8L));
        bindRequest("10.1.2.3", "203.0.113.7", null);

        var actor = resolver.resolve();

        assertEquals(ActorType.BOT, actor.type());
        assertEquals("203.0.113.7", actor.sourceIp());
    }

    @Test
    void resolve_mapsAMachineTokenToTheSystemActor() {
        authOf(AppAuthImpl.ofRunner(3L));

        var actor = resolver.resolve();
        assertEquals(ActorType.SYSTEM, actor.type());
        assertEquals("runner:3", actor.identifier());
    }

    @Test
    void resolve_isEmptyWithoutAuth() {
        assertNull(resolver.resolve());
    }

    @Test
    void resolve_mapsTheSentinelsToTheirActors() {
        authOf(Auths.SYSTEM);
        var system = resolver.resolve();
        assertEquals(ActorType.SYSTEM, system.type());
        assertNull(system.identifier());

        authOf(Auths.ANONYMOUS);
        var anonymous = resolver.resolve();
        assertEquals(ActorType.ANONYMOUS, anonymous.type());
        assertNull(anonymous.identifier());
    }

    @Test
    void resolve_prefersTheForwardedActorForAMachineCaller() {
        authOf(AppAuthImpl.ofInternal(1L));
        bindRequest("10.1.2.3", null, actor(ActorType.USER, "user:7"));

        var actor = resolver.resolve();

        assertEquals("user:7", actor.identifier());
        // The person never touched this hop, but the hop is where the record is written.
        assertEquals("10.1.2.3", actor.sourceIp());
    }

    @Test
    void resolve_ignoresTheForwardedActorForAnAccountCaller() {
        authOf(user(9L));
        bindRequest("10.1.2.3", null, actor(ActorType.USER, "user:7"));

        assertEquals(9L, resolver.resolve().accountId());
    }

    @Test
    void resolve_keepsTheForwardedType() {
        bindRequest("10.1.2.3", null, actor(ActorType.EXTERNAL, "external:octocat"));

        assertEquals(ActorType.EXTERNAL, resolver.resolve().type());
    }

    @Test
    void resolve_prefersTheInProcessDeclaration() {
        authOf(user(9L));
        var declared = actor(ActorType.EXTERNAL, "external:octocat");

        assertSame(declared, Actors.scope(declared, resolver::resolve));
    }

    @Test
    void resolve_mapsADetachedAuthIntoNoActor() {
        authOf(new DetachedDelegate());

        assertNull(resolver.resolve());
    }

    @Test
    void attribute_completesADeclaredActorWithTheHopIp() {
        authOf(AppAuthImpl.ofBot(8L));
        bindRequest("10.1.2.3", null, null);

        var declared = actor(ActorType.USER, "user:7");

        assertEquals("10.1.2.3", resolver.enrich(declared).sourceIp());
    }

    @Test
    void attribute_keepsADeclaredIp() {
        bindRequest("10.1.2.3", null, null);

        var declared = actor(ActorType.USER, "user:7").withSourceIp("198.51.100.9");

        assertEquals("198.51.100.9", resolver.enrich(declared).sourceIp());
    }

    @Test
    void attribute_givesTheHopIpToAMachineDeclaredActor() {
        bindRequest("10.1.2.3", null, null);

        var declared = actor(ActorType.EXTERNAL, "external:octocat");

        assertEquals("10.1.2.3", resolver.enrich(declared).sourceIp());
    }

    @Test
    void attribute_resolvesWhenNothingWasDeclared() {
        authOf(user(7L));
        bindRequest("10.1.2.3", null, null);

        assertEquals(7L, resolver.enrich(null).accountId());
    }

    @Test
    void requestSourceIp_isNullWithoutRequest() {
        assertNull(resolver.resolveSourceIp());
    }

    @Test
    void requestSourceIp_trustsTheForwardedChainOnlyBehindATrustedProxy() {
        bindRequest("10.1.2.3", "203.0.113.7, 10.1.2.3", null);

        assertEquals("203.0.113.7", resolver.resolveSourceIp());
    }

    /**
     * The leftmost entry is whatever the client chose to send; only a trusted peer makes the chain meaningful.
     */
    @Test
    void requestSourceIp_ignoresAForwardedHeaderFromAnUntrustedPeer() {
        bindRequest("8.8.8.8", "1.2.3.4", null);

        assertEquals("8.8.8.8", resolver.resolveSourceIp());
    }

    @Test
    void requestSourceIp_fallsBackToThePeerWithoutAHeader() {
        bindRequest("10.1.2.3", null, null);
        assertEquals("10.1.2.3", resolver.resolveSourceIp());

        bindRequest("10.1.2.3", "   ", null);
        assertEquals("10.1.2.3", resolver.resolveSourceIp());
    }

    private static void bindRequest(
            String remoteAddr, @Nullable String forwardedFor, @Nullable Actor forwarded
    ) {
        var request = new MockHttpServletRequest();
        request.setRemoteAddr(remoteAddr);
        if (forwardedFor != null) {
            request.addHeader("X-Forwarded-For", forwardedFor);
        }
        if (forwarded != null) {
            request.setAttribute(ActorKeys.REQUEST_ATTR, forwarded);
        }
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
    }

    private static class DetachedDelegate implements AppAuth, DelegateAuthSubject<AppAuth> {

        @Override
        public AppAuth delegated() {
            return null;
        }

        @Override
        public AppAuth unwrap() {
            return null;
        }

        @Override
        public String identifier() {
            return "detached";
        }

        @Override
        public Long sid() {
            return 9L;
        }

        @Override
        public SubjectKind kind() {
            return SubjectKind.USER;
        }

        @Override
        public String displayName() {
            return null;
        }

        @Override
        public AuthAttrs attrs() {
            return AuthAttrs.empty();
        }

        @Override
        public Instant expireAt() {
            return null;
        }
    }
}
