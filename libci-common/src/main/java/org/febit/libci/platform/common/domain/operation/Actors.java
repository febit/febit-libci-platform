/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.operation;

import org.febit.lang.func.ThrowingCallable;
import org.febit.lang.jackson.JacksonUtils;

import org.febit.libci.platform.common.auth.Auths;
import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.common.domain.auth.SubjectIds;
import org.febit.libci.platform.common.domain.auth.SubjectKind;
import org.febit.libci.platform.common.util.LocalScope;

import lombok.experimental.UtilityClass;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

@Slf4j
@UtilityClass
public class Actors {

    public static final LocalScope<Actor> SCOPE = new LocalScope<>();

    @Nullable
    public static Actor of(@Nullable AppAuth auth) {
        var subject = auth == null ? null : auth.unwrap();
        if (subject == null || subject.kind() == null) {
            return null;
        }
        if (Auths.isSystem(subject)) {
            return new ActorImpl(ActorType.SYSTEM, null, null);
        }
        if (Auths.isAnonymous(subject)) {
            return new ActorImpl(ActorType.ANONYMOUS, null, null);
        }
        return new ActorImpl(ActorType.of(subject.kind()), subject.identifier(), null);
    }

    @Nullable
    public static Actor scoped() {
        return SCOPE.get().orElse(null);
    }

    public static void scope(@Nullable Actor actor, Runnable runnable) {
        if (actor == null) {
            runnable.run();
            return;
        }
        SCOPE.run(actor, runnable);
    }

    public static <T, E extends Throwable> T scope(
            @Nullable Actor actor, ThrowingCallable<T, E> callable
    ) throws E {
        if (actor == null) {
            return callable.call();
        }
        return SCOPE.call(actor, callable);
    }

    public static String encode(Actor actor) {
        // Copy to a concrete snapshot first: a live or delegated Actor must never be serialized as-is.
        var json = JacksonUtils.toJsonString(ActorImpl.copyOf(actor));
        return Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(json.getBytes(StandardCharsets.UTF_8));
    }

    @Nullable
    public static Actor decode(@Nullable String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            var json = new String(Base64.getUrlDecoder().decode(raw), StandardCharsets.UTF_8);
            var parsed = JacksonUtils.parse(json, ActorImpl.class);
            var identifier = parsed.identifier();
            if (identifier == null) {
                return switch (parsed.type()) {
                    case SYSTEM, ANONYMOUS -> new ActorImpl(parsed.type(), null, parsed.sourceIp());
                    default -> {
                        log.warn("[Actor] Discard actor header with missing identity: {}", parsed);
                        yield null;
                    }
                };
            }
            if (identifier.isBlank()) {
                log.warn("[Actor] Discard actor header with blank identity: {}", parsed);
                return null;
            }
            if (!namesTheSameSubject(parsed)) {
                log.warn("[Actor] Discard actor header whose identity contradicts its type: {}", parsed);
                return null;
            }
            // The carried IP is the client IP resolved at the trusted edge; preserve it with the identity.
            return new ActorImpl(parsed.type(), identifier, parsed.sourceIp());
        } catch (Exception e) {
            log.warn("[Actor] Discard malformed actor header", e);
            return null;
        }
    }

    private static boolean namesTheSameSubject(Actor actor) {
        var identity = SubjectIds.parse(actor.identifier());
        if (identity == null) {
            return false;
        }
        var kind = SubjectKind.find(identity.scope());
        return kind != null && ActorType.of(kind) == actor.type();
    }
}
