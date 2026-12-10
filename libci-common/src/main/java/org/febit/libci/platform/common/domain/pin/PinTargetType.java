/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.pin;

import com.fasterxml.jackson.annotation.JsonCreator;
import org.febit.lang.IEnumNameValued;
import org.febit.lang.jackson.JacksonTypes;
import org.febit.lang.jackson.JacksonUtils;
import org.febit.lang.util.Maps;
import tools.jackson.databind.JavaType;

import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Map;

@lombok.Getter
@lombok.RequiredArgsConstructor
public enum PinTargetType implements IEnumNameValued {

    PROJECT("projects", list(Long.class)),

    GIT_REPO("git-repos", list(Long.class)),
    ;

    private static final Map<String, PinTargetType> MAPPING = Maps.mappingMultiKeys(
            values(),
            PinTargetType::name,
            PinTargetType::getUrlSegment
    );

    private final String urlSegment;

    private final JavaType javaType;

    private static JavaType list(Class<?> elementType) {
        return JacksonTypes.FACTORY.constructCollectionType(List.class, elementType);
    }

    @Nullable
    @JsonCreator
    public static PinTargetType creator(String key) {
        return MAPPING.get(key);
    }

    @Nullable
    public <T> T convert(@Nullable Object raw) {
        if (raw == null) {
            return null;
        }
        return JacksonUtils.to(raw, javaType);
    }
}
