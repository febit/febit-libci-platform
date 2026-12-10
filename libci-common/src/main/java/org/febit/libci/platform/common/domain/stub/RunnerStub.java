/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.stub;

import org.jspecify.annotations.Nullable;

public record RunnerStub(
        long id
) {

    @Nullable
    public static RunnerStub ofNullable(@Nullable Long id) {
        return id == null ? null : new RunnerStub(id);
    }

    public static RunnerStub of(long id) {
        return new RunnerStub(id);
    }
}
