/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.auth;

import org.junit.jupiter.api.Test;

import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.common.domain.auth.AppAuthImpl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

class AuthsTest {

    private final AppAuth subject = Auths.ANONYMOUS;

    @Test
    void scope_runnable_bindsDuringAndUnbindsAfter() {
        assertThat(Auths.SCOPE.get()).isEmpty();

        final AppAuth[] seen = new AppAuth[1];
        Auths.scope(subject, () -> seen[0] = Auths.SCOPE.get().orElse(null));

        assertSame(subject, seen[0]);
        assertThat(Auths.SCOPE.get()).isEmpty();
    }

    @Test
    void scope_callable_returnsValueAndUnbinds() {
        String result = Auths.scope(subject, () -> {
            assertThat(Auths.SCOPE.get()).contains(subject);
            return "ok";
        });

        assertEquals("ok", result);
        assertThat(Auths.SCOPE.get()).isEmpty();
    }

    @Test
    void scope_unbindsEvenWhenRunnableThrows() {
        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> Auths.scope(subject, () -> {
                    throw new RuntimeException("boom");
                }));

        assertEquals("boom", ex.getMessage());
        assertThat(Auths.SCOPE.get()).isEmpty();
    }

    /**
     * A machine subject numbers its own table, so a job or runner id equal to a built-in account id must not be
     * misread as anonymous or system: a job id of 401 would otherwise be rejected on every request.
     */
    @Test
    void anonymous_isMatchedByKindAndSidTogether() {
        assertTrue(Auths.isAnonymous(Auths.ANONYMOUS));
        assertFalse(Auths.isAnonymous(AppAuthImpl.ofRunnerJob(401L, b -> {
        })));
        assertFalse(Auths.isAnonymous(AppAuthImpl.ofInternal(401L)));
    }

    @Test
    void system_isMatchedByKindAndSidTogether() {
        assertTrue(Auths.isSystem(Auths.SYSTEM));
        assertFalse(Auths.isSystem(AppAuthImpl.ofRunnerJob(101L, b -> {
        })));
        assertFalse(Auths.isSystem(AppAuthImpl.ofRunner(101L)));
    }

    @Test
    void nested_scope_restoresOuterSubject() {
        Auths.scope(Auths.SYSTEM, () -> {
            assertThat(Auths.SCOPE.get()).contains(Auths.SYSTEM);

            Auths.scope(Auths.ADMIN, () -> {
                assertThat(Auths.SCOPE.get()).contains(Auths.ADMIN);
            });

            assertThat(Auths.SCOPE.get()).contains(Auths.SYSTEM);
        });
        assertThat(Auths.SCOPE.get()).isEmpty();
    }
}
