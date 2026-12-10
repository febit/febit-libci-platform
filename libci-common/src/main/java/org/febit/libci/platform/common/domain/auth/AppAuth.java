/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.auth;

import org.febit.boot.auth.AuthSubject;

import org.jspecify.annotations.Nullable;

import java.time.Instant;

public interface AppAuth extends AuthSubject {

    SubjectKind kind();

    Long sid();

    @Nullable
    String displayName();

    AuthAttrs attrs();

    @Nullable
    Instant expireAt();

    @Nullable
    default AppAuth unwrap() {
        return this;
    }
}
