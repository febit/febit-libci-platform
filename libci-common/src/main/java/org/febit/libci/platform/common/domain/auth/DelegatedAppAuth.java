/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.auth;

import org.febit.boot.auth.DelegateAuthSubject;

import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.function.Supplier;

public interface DelegatedAppAuth extends AppAuth, DelegateAuthSubject<AppAuth> {

    static DelegatedAppAuth delegate(Supplier<AppAuth> supplier) {
        return supplier::get;
    }

    @Override
    default SubjectKind kind() {
        return delegated().kind();
    }

    @Override
    default Long sid() {
        return delegated().sid();
    }

    @Nullable
    @Override
    default String displayName() {
        var delegated = delegated();
        return delegated == null ? null : delegated.displayName();
    }

    @Override
    default AuthAttrs attrs() {
        var delegated = delegated();
        return delegated == null ? AuthAttrs.empty() : delegated.attrs();
    }

    @Nullable
    @Override
    default Instant expireAt() {
        var delegated = delegated();
        return delegated == null ? null : delegated.expireAt();
    }

    @Nullable
    default AppAuth unwrap() {
        var delegated = delegated();
        return delegated == null ? null : delegated.unwrap();
    }
}
