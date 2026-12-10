/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.client.config;

import org.febit.libci.platform.common.auth.AuthTokenCodec;
import org.febit.libci.platform.common.auth.Auths;
import org.febit.libci.platform.common.auth.InternalTokenGenerator;
import org.febit.libci.platform.common.domain.auth.AppAuthImpl;
import org.febit.libci.platform.common.domain.auth.InternalToken;
import org.febit.libci.platform.common.security.SecretString;

import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.function.Supplier;

/**
 * Supplies the internal token for outgoing calls; renewal starts at half-life.
 */
@Slf4j
@lombok.RequiredArgsConstructor(access = lombok.AccessLevel.PACKAGE)
public class WorkflowTokenProvider {

    private static final Duration SELF_SIGN_TTL = Duration.ofHours(1);

    private final Clock clock;
    @Nullable
    private final SecretString fixedToken;
    @Nullable
    private final Supplier<InternalToken> minter;

    @Nullable
    private SecretString cached;
    @Nullable
    private Instant renewAt;

    static WorkflowTokenProvider of(
            WorkflowClientProps props,
            @Nullable InternalTokenGenerator generator,
            @Nullable AuthTokenCodec tokenCodec
    ) {
        var fixed = props.token();
        if (fixed != null && !fixed.isBlank()) {
            return new WorkflowTokenProvider(Clock.systemUTC(), fixed, null);
        }
        if ( generator != null) {
            return new WorkflowTokenProvider(
                    Clock.systemUTC(),
                    null,
                    () -> generator.forInternal()
            );
        }
        if (tokenCodec != null) {
            var clock = Clock.systemUTC();
            log.info(
                    "[WorkflowClient] No token configured (app.workflow.client.token), self-signing as internal:{}",
                    Auths.SERVICE_ID
            );
            return new WorkflowTokenProvider(clock, null, () -> {
                var expireAt = clock.instant().plus(SELF_SIGN_TTL);
                var token = tokenCodec.generate(AppAuthImpl.ofInternal(Auths.SERVICE_ID), expireAt);
                return new InternalToken(Auths.SERVICE_ID, token, expireAt);
            });
        }
        log.warn(
                "[WorkflowClient] No token and no AuthTokenCodec available, calls will be anonymous"
        );
        return new WorkflowTokenProvider(Clock.systemUTC(), null, null);
    }

    @Nullable
    public SecretString token() {
        if (fixedToken != null) {
            return fixedToken;
        }
        if (minter == null) {
            return null;
        }
        synchronized (this) {
            var now = clock.instant();
            if (cached == null || shouldRenew(now)) {
                var issued = minter.get();
                var value = issued.token();
                if (value == null || value.isBlank()) {
                    throw new IllegalStateException("Minted an empty internal token, internalId=" + issued.id());
                }
                cached = value;
                renewAt = computeRenewAt(now, issued.tokenExpiresAt());
                log.info("[WorkflowClient] Internal token minted internalId={} renewAt={}", issued.id(), renewAt);
            }
            return cached;
        }
    }

    private boolean shouldRenew(Instant now) {
        return renewAt != null && !now.isBefore(renewAt);
    }

    @Nullable
    private static Instant computeRenewAt(Instant mintedAt, @Nullable Instant expiresAt) {
        if (expiresAt == null) {
            return null;
        }
        var lifetime = Duration.between(mintedAt, expiresAt);
        return mintedAt.plus(lifetime.dividedBy(2));
    }
}
