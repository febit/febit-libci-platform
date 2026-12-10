/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.util;

import org.febit.lang.func.ThrowingCallable;

import java.util.Optional;

/**
 * A reentrant binding visible only within the dynamic scope that sets it.
 */
public final class LocalScope<T> {

    private final ScopedValue<T> scoped = ScopedValue.newInstance();

    public Optional<T> get() {
        return scoped.isBound() ? Optional.ofNullable(scoped.get()) : Optional.empty();
    }

    public T require() {
        if (!scoped.isBound()) {
            throw new IllegalStateException("No value bound to this scope on the current thread.");
        }
        return scoped.get();
    }

    public void run(@lombok.NonNull T value, Runnable body) {
        ScopedValue.where(scoped, value).run(body);
    }

    public <R, E extends Throwable> R call(@lombok.NonNull T value, ThrowingCallable<R, E> body) throws E {
        return ScopedValue.where(scoped, value).call(body::call);
    }

    public Runnable wrap(@lombok.NonNull T value, Runnable body) {
        return () -> run(value, body);
    }
}
