/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.operation;

import org.febit.boot.auth.AuthSubject;

import org.febit.libci.platform.common.domain.auth.SubjectIds;

import org.jspecify.annotations.Nullable;

public interface Actor extends AuthSubject {

    ActorType type();

    @Nullable
    String sourceIp();

    Actor withSourceIp(@Nullable String ip);

    @Nullable
    default Long accountId() {
        return type().isAccount() ? SubjectIds.idOf(identifier()) : null;
    }

    @Nullable
    default Actor unwrap() {
        return this;
    }
}
