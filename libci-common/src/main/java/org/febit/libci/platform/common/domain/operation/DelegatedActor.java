/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.operation;

import org.febit.boot.auth.DelegateAuthSubject;

import org.jspecify.annotations.Nullable;

import java.util.function.Supplier;

/**
 * A lazy {@link Actor} that forwards every access to a delegate resolved on demand, mirroring
 * {@code DelegatedAppAuth}. Business code is injected the proxy (an {@link Actor}) and only reads
 * it; the actual resolution lives behind {@link #delegated()}.
 */
public interface DelegatedActor extends Actor, DelegateAuthSubject<Actor> {

    static DelegatedActor delegate(Supplier<Actor> supplier) {
        return supplier::get;
    }

    @Override
    default ActorType type() {
        return delegated().type();
    }

    @Nullable
    @Override
    default String sourceIp() {
        var delegated = delegated();
        return delegated == null ? null : delegated.sourceIp();
    }

    @Override
    default Actor withSourceIp(@Nullable String ip) {
        var delegated = delegated();
        return delegated == null ? null : delegated.withSourceIp(ip);
    }

    @Nullable
    default Actor unwrap() {
        var delegated = delegated();
        return delegated == null ? null : delegated.unwrap();
    }
}
