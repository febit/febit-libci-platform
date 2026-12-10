/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.operation;

import org.junit.jupiter.api.Test;
import org.tabletest.junit.TableTest;

import org.febit.libci.platform.common.auth.Auths;
import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.common.domain.auth.AppAuthImpl;
import org.febit.libci.platform.common.domain.auth.AuthAttrs;
import org.febit.libci.platform.common.domain.auth.DelegatedAppAuth;
import org.febit.libci.platform.common.domain.auth.SubjectIds;
import org.febit.libci.platform.common.domain.auth.SubjectKind;

import org.jspecify.annotations.Nullable;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

class ActorsTest {

    private static Actor actor(ActorType type, String identifier) {
        return new ActorImpl(type, identifier, null);
    }

    private static AppAuth auth(SubjectKind kind, long sid) {
        return AppAuthImpl.builder()
                .sid(sid)
                .identifier(SubjectIds.of(kind, sid))
                .kind(kind)
                .attrs(AuthAttrs.empty())
                .build();
    }

    @Nullable
    private static String currentIdentifier() {
        return Actors.SCOPE.get()
                .map(Actor::identifier)
                .orElse(null);
    }

    @Test
    void of_isEmptyWithoutASubject() {
        assertNull(Actors.of(null));
        assertNull(Actors.of(DelegatedAppAuth.delegate(() -> null)));
    }

    @Test
    void of_resolvesSentinelsToTheirTerminalTypes() {
        var system = Actors.of(Auths.SYSTEM);
        assertNotNull(system);
        assertEquals(ActorType.SYSTEM, system.type());
        assertNull(system.identifier());

        var anonymous = Actors.of(Auths.ANONYMOUS);
        assertNotNull(anonymous);
        assertEquals(ActorType.ANONYMOUS, anonymous.type());
        assertNull(anonymous.identifier());
    }

    @Test
    void of_foldsASubjectWithoutKindIntoNoActor() {
        var auth = AppAuthImpl.builder()
                .sid(7L)
                .identifier("zhangsan")
                .build();

        assertNull(Actors.of(auth));
    }

    @TableTest("""
            Scenario   | kind       | sid | type
            user       | USER       | 7   | USER
            bot        | BOT        | 8   | BOT
            external   | EXTERNAL   | 4   | EXTERNAL
            runner     | RUNNER     | 3   | SYSTEM
            runner job | RUNNER_JOB | 9   | SYSTEM
            internal    | INTERNAL    | 5   | SYSTEM
            git webhook | GIT_WEBHOOK | 6   | SYSTEM
            """)
    void of_projectsOnlyAttributionTermini(SubjectKind kind, long sid, String type) {
        var actor = Actors.of(auth(kind, sid));

        assertNotNull(actor);
        assertEquals(ActorType.valueOf(type), actor.type());
        assertEquals(SubjectIds.of(kind, sid), actor.identifier());
        assertNull(actor.sourceIp());
    }

    @Test
    void scoped_isEmptyWhenUnset() {
        assertNull(Actors.scoped());
    }

    @Test
    void scoped_returnsTheLocalScope() {
        var scoped = actor(ActorType.EXTERNAL, "external:octocat");

        assertSame(scoped, Actors.scope(scoped, Actors::scoped));
    }

    @Test
    void scope_bindsDuringAndRestoresAfter() {
        var seen = Actors.scope(actor(ActorType.USER, "user:1"), ActorsTest::currentIdentifier);

        assertEquals("user:1", seen);
        assertNull(currentIdentifier());
    }

    @Test
    void nested_scope_restoresOuterActor() {
        var seen = Actors.scope(actor(ActorType.USER, "user:1"), () -> {
            Actors.scope(actor(ActorType.USER, "user:2"), () -> {
            });
            return currentIdentifier();
        });

        assertEquals("user:1", seen);
    }

    @Test
    void nested_scope_innermostWinsWhileNested() {
        var seen = Actors.scope(actor(ActorType.USER, "user:1"), () ->
                Actors.scope(actor(ActorType.USER, "user:2"), ActorsTest::currentIdentifier));

        assertEquals("user:2", seen);
    }
}
