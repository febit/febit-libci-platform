/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.console.model;

import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

public record KeysetPage<V, I>(
        List<V> rows,
        @Nullable I nextAfter
) {
    /*
     * {@code rows} must be a size + 1 peek: more than {@code size} rows means a next page exists.
     */
    public static <V, I> KeysetPage<V, I> of(List<V> rows, int size, Function<V, I> idOf) {
        if (rows.size() <= size) {
            return new KeysetPage<>(rows, null);
        }
        var page = new ArrayList<>(rows.subList(0, size));
        return new KeysetPage<>(page, idOf.apply(page.getLast()));
    }
}
