/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.boot.auth;

import org.febit.boot.auth.web.RequestAttributeAuthSupplier;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.common.domain.operation.Actor;
import org.febit.libci.platform.common.domain.operation.Actors;
import org.febit.libci.platform.common.web.ActorKeys;
import org.febit.libci.platform.common.web.ClientIpResolver;

import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;

import static org.febit.lang.util.Defaults.nvl;

@Component
@RequiredArgsConstructor
public class ActorResolver implements ActorEnricher {

    private static final RequestAttributeAuthSupplier<Actor> FORWARDED =
            RequestAttributeAuthSupplier.create(ActorKeys.REQUEST_ATTR, Actor.class);

    private final ObjectProvider<AppAuth> authProvider;
    private final ClientIpResolver clientIpResolver;

    /** The current actor, fully resolved and IP-enriched; {@code null} when there is none. */
    @Nullable
    public Actor resolve() {
        return enrich(null);
    }

    /**
     * Merges a declared actor with the current caller, attaching the hop IP. A {@code null} declared
     * actor falls back to the resolved caller.
     */
    @Nullable
    public Actor enrich(@Nullable Actor declared) {
        var actor = nvl(declared, this::caller);
        if (actor == null || actor.sourceIp() != null) {
            return actor;
        }
        return actor.withSourceIp(resolveSourceIp());
    }

    @Nullable
    private Actor caller() {
        var declared = Actors.SCOPE.get().orElse(null);
        if (declared != null) {
            return declared;
        }
        var forwarded = FORWARDED.get().orElse(null);
        var caller = Actors.of(authProvider.getIfAvailable());
        if (caller == null) {
            return forwarded;
        }
        return caller.type().isAccount() || forwarded == null ? caller : forwarded;
    }

    @Nullable
    String resolveSourceIp() {
        return clientIpResolver.resolve();
    }
}
