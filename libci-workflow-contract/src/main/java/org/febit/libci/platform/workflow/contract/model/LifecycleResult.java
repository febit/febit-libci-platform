/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.contract.model;

import org.febit.lang.protocol.IResponse;

import org.jspecify.annotations.Nullable;

public sealed interface LifecycleResult<T> permits LifecycleResult.Ok, LifecycleResult.Error {

    static <T> LifecycleResult<T> ok() {
        return new Ok<>(null);
    }

    static <T> LifecycleResult<T> ok(T value) {
        return new Ok<>(value);
    }

    static <T> LifecycleResult<T> failed(LifecycleErrors error, String detail, Object... args) {
        return new Error<>(error, error.format(detail, args));
    }

    default boolean isOk() {
        return this instanceof Ok;
    }

    default @Nullable T value() {
        return this instanceof Ok<T>(var v) ? v : null;
    }

    default IResponse<T> toResponse() {
        return this instanceof Error<T> error
                ? error.response()
                : IResponse.ok(value());
    }

    default IResponse<Void> toVoidResponse() {
        return toResponse().cleanData();
    }

    default @Nullable LifecycleErrors error() {
        return this instanceof Error<T> error ? error.error() : null;
    }

    default @Nullable String message() {
        return this instanceof Error<T> error ? error.message() : null;
    }

    default <R> LifecycleResult<R> propagate() {
        if (this instanceof Error<?>(var error, var msg)) {
            return new Error<>(error, msg);
        }
        throw new IllegalStateException("Cannot propagate a successful result");
    }

    record Ok<T>(@Nullable T value) implements LifecycleResult<T> {
    }

    record Error<T>(LifecycleErrors error, String message) implements LifecycleResult<T> {

        IResponse<T> response() {
            return IResponse.failed(error.getStatus(), error.name(), message);
        }
    }
}
