/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.auth;

import org.febit.lang.func.ThrowingCallable;

import org.febit.libci.platform.common.domain.auth.AppAuth;
import org.febit.libci.platform.common.domain.auth.AppAuthImpl;
import org.febit.libci.platform.common.domain.auth.SubjectIds;
import org.febit.libci.platform.common.domain.auth.SubjectKind;
import org.febit.libci.platform.common.util.LocalScope;

import lombok.experimental.UtilityClass;
import org.jspecify.annotations.Nullable;

@UtilityClass
public class Auths {

    public static final LocalScope<AppAuth> SCOPE = new LocalScope<>();

    private static final long ANONYMOUS_ID = 401L;
    private static final long SYSTEM_ID = 101L;
    private static final long ADMIN_ID = 201L;

    public static final AppAuth ANONYMOUS = AppAuthImpl.builder()
            .sid(ANONYMOUS_ID)
            .kind(SubjectKind.USER)
            .identifier(SubjectIds.of(SubjectKind.USER, ANONYMOUS_ID))
            .displayName("Anonymous")
            .build();

    public static final AppAuth SYSTEM = AppAuthImpl.builder()
            .sid(SYSTEM_ID)
            .kind(SubjectKind.BOT)
            .identifier(SubjectIds.of(SubjectKind.BOT, SYSTEM_ID))
            .displayName("System")
            .build();

    public static final AppAuth ADMIN = AppAuthImpl.builder()
            .sid(ADMIN_ID)
            .kind(SubjectKind.USER)
            .identifier(SubjectIds.of(SubjectKind.USER, ADMIN_ID))
            .displayName("Admin")
            .build();

    /**
     * Id of a service acting on its own behalf (an {@code INTERNAL} subject). Outside every row id space, and not an
     * account: an internal token is a machine subject, not the "no caller" system identity.
     */
    public static final long SERVICE_ID = 0L;

    /**
     * Compares both kind and sid: a job id or runner id equal to {@code 401} must not be read as the anonymous account.
     */
    public static boolean isAnonymous(AppAuth auth) {
        return auth.kind() == ANONYMOUS.kind() && ANONYMOUS.sid().equals(auth.sid());
    }

    public static boolean isSystem(AppAuth auth) {
        return auth.kind() == SYSTEM.kind() && SYSTEM.sid().equals(auth.sid());
    }

    @Nullable
    public static Long accountIdOf(@Nullable SubjectKind kind, @Nullable Long sid) {
        return kind != null && kind.isAccount() ? sid : null;
    }

    @Nullable
    public static Long accountIdOf(AppAuth auth) {
        return accountIdOf(auth.kind(), auth.sid());
    }

    public static void scope(AppAuth subject, Runnable runnable) {
        SCOPE.run(subject, runnable);
    }

    public static <T, E extends Throwable> T scope(
            AppAuth subject, ThrowingCallable<T, E> callable
    ) throws E {
        return SCOPE.call(subject, callable);
    }
}
