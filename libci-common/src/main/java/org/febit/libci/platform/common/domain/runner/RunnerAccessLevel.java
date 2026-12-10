/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.runner;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import org.febit.lang.Valued;
import org.febit.lang.util.Maps;

import java.util.Map;

@lombok.Getter
@lombok.RequiredArgsConstructor
public enum RunnerAccessLevel implements Valued<String> {

    NOT_PROTECTED("not_protected"),
    REF_PROTECTED("ref_protected"),
    ;

    private static final Map<String, RunnerAccessLevel> MAP = Maps.mappingMultiKeys(
            values(),
            RunnerAccessLevel::name,
            RunnerAccessLevel::getValue
    );

    @JsonValue
    private final String value;

    @JsonCreator
    public static RunnerAccessLevel of(String value) {
        return MAP.get(value);
    }
}
