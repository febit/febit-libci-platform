/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.access;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import org.febit.lang.util.Maps;

import org.febit.libci.platform.common.domain.auth.ResourceType;

import org.jspecify.annotations.Nullable;

import java.util.Map;

@lombok.Getter
@lombok.RequiredArgsConstructor
public enum RunnerAccess implements Access {

    VIEW("view"),
    MANAGE("manage"),
    ;

    private static final Map<String, RunnerAccess> MAPPING =
            Maps.mappingMultiKeys(values(), RunnerAccess::getValue, RunnerAccess::name);
    @JsonValue
    private final String value;

    @Nullable
    @JsonCreator
    public static RunnerAccess of(String value) {
        return MAPPING.get(value);
    }

    @Override
    public ResourceType resource() {
        return ResourceType.RUNNER;
    }
}
