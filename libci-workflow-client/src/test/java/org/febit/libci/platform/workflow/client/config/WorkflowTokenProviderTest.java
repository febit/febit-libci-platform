/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.client.config;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.auth.AuthTokenCodec;
import org.febit.libci.platform.common.auth.Auths;
import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.common.domain.auth.InternalToken;
import org.febit.libci.platform.common.domain.auth.SubjectKind;
import org.febit.libci.platform.common.security.SecretString;

import org.jspecify.annotations.Nullable;

import java.net.URI;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class WorkflowTokenProviderTest {

    private static final Instant T0 = Instant.parse("2026-01-01T00:00:00Z");
    private static final Duration TTL = Duration.ofMinutes(10);
    private static final long INTERNAL_ID = 7L;

    @Test
    void fixedTokenIsUsedAsIs() {
        var provider = new WorkflowTokenProvider(Clock.fixed(T0, ZoneOffset.UTC), SecretString.of("fixed"), () -> {
            throw new AssertionError("must not mint");
        });

        assertEquals("fixed", provider.token().reveal());
    }

    @Test
    void configuredTokenIsRevealedFromProps() {
        var props = new WorkflowClientProps(
                URI.create("http://workflow"), SecretString.of("configured")
        );

        assertEquals("configured", WorkflowTokenProvider.of(props, null, null).token().reveal());
    }

    @Test
    void mintedTokenIsReusedUntilHalfLifetimeElapsed() {
        var clock = new MutableClock();
        var counter = new AtomicInteger();
        var provider = new WorkflowTokenProvider(clock, null, minter(clock, counter, TTL));

        assertEquals("t1", provider.token().reveal());
        clock.advance(TTL.dividedBy(2).minusSeconds(1));
        assertEquals("t1", provider.token().reveal());

        clock.advance(Duration.ofSeconds(2));
        assertEquals("t2", provider.token().reveal());
        assertEquals("t2", provider.token().reveal());
    }

    @Test
    void tokenWithoutExpiryIsNeverRenewed() {
        var clock = new MutableClock();
        var counter = new AtomicInteger();
        var provider = new WorkflowTokenProvider(clock, null, minter(clock, counter, null));

        assertEquals("t1", provider.token().reveal());
        clock.advance(Duration.ofDays(30));
        assertEquals("t1", provider.token().reveal());
    }

    @Test
    void emptyMintedTokenIsRejected() {
        var provider = new WorkflowTokenProvider(
                new MutableClock(), null,
                () -> new InternalToken(INTERNAL_ID, SecretString.of(" "), T0.plus(TTL))
        );

        assertThrows(IllegalStateException.class, provider::token);
    }

    @Test
    void noTokenConfiguredYieldsNull() {
        var props = new WorkflowClientProps(URI.create("http://workflow"), null);

        assertNull(WorkflowTokenProvider.of(props, null, null).token());
    }

    @Test
    void mintsThroughTheInternalTokenGenerator() {
        var props = new WorkflowClientProps(URI.create("http://workflow"), null);

        var token = WorkflowTokenProvider.of(props, () ->
                new InternalToken(INTERNAL_ID, SecretString.of("minted-" + INTERNAL_ID), Instant.now().plus(TTL)),
                null
        ).token();

        assertEquals("minted-7", token.reveal());
    }

    @Test
    void selfSignsWhenNoTokenConfigured() {
        var props = new WorkflowClientProps(URI.create("http://workflow"), null);
        var codec = new StubCodec();

        var provider = WorkflowTokenProvider.of(props, null, codec);

        assertEquals("self-1", provider.token().reveal());
        assertEquals("self-1", provider.token().reveal());
        assertEquals(1, codec.minted.get());
        assertEquals(SubjectKind.INTERNAL, codec.kind);
        assertEquals(Auths.SERVICE_ID, codec.sid);
    }

    private static class StubCodec implements AuthTokenCodec {

        private final AtomicInteger minted = new AtomicInteger();
        private SubjectKind kind;
        private Long sid;

        @Override
        public SecretString generate(AppAuth auth, Instant expireAt) {
            this.kind = auth.kind();
            this.sid = auth.sid();
            return SecretString.of("self-" + minted.incrementAndGet());
        }

        @Override
        public AppAuth parse(SecretString token) {
            throw new UnsupportedOperationException();
        }

        @Override
        public String signingKeyIdOf(SecretString token) {
            return null;
        }
    }

    private static Supplier<InternalToken> minter(
            MutableClock clock, AtomicInteger counter, @Nullable Duration ttl
    ) {
        return () -> new InternalToken(
                INTERNAL_ID,
                SecretString.of("t" + counter.incrementAndGet()),
                ttl == null ? null : clock.instant().plus(ttl)
        );
    }

    private static class MutableClock extends Clock {

        private Instant now = T0;

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}
