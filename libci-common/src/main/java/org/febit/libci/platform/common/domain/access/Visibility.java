/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.access;

import com.fasterxml.jackson.annotation.JsonCreator;
import org.febit.lang.IEnumNameValued;
import org.febit.lang.util.Maps;

import org.jspecify.annotations.Nullable;

import java.util.Map;

@lombok.Getter
@lombok.RequiredArgsConstructor
public enum Visibility implements IEnumNameValued {

    PRIVATE,
    INTERNAL,
    PUBLIC;

    private static final Map<String, Visibility> MAPPING =
            Maps.mappingMultiKeys(values(),
                    Visibility::name,
                    v -> v.name().toLowerCase()
            );

    @Nullable
    @JsonCreator
    public static Visibility of(String value) {
        return MAPPING.get(value);
    }
}
