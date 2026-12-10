/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.auth;

import com.fasterxml.jackson.annotation.JsonCreator;
import org.febit.lang.IEnumNameValued;
import org.febit.lang.util.Maps;

import org.jspecify.annotations.Nullable;

import java.util.Map;

@lombok.Getter
@lombok.RequiredArgsConstructor
public enum ResourceType implements IEnumNameValued {

    SPACE,
    PROJECT,
    PIPELINE_PLAN,
    RUNNER,
    GIT_REPO,
    GIT_WEBHOOK,
    JOB,
    PIPELINE,
    STAGE,
    JOB_ATTEMPT,
    ;

    private static final Map<String, ResourceType> MAPPING =
            Maps.mappingMultiKeys(values(), ResourceType::getValue);

    @Nullable
    @JsonCreator
    public static ResourceType of(String value) {
        return MAPPING.get(value);
    }
}
