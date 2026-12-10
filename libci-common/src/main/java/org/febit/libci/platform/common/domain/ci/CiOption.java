/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.ci;

import com.fasterxml.jackson.annotation.JsonCreator;
import org.febit.lang.IEnumNameValued;
import org.febit.lang.jackson.JacksonTypes;
import org.febit.lang.jackson.JacksonUtils;
import org.febit.lang.util.Maps;
import tools.jackson.databind.JavaType;

import lombok.experimental.UtilityClass;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Map;

import static org.febit.lang.util.Defaults.nvl;

@lombok.RequiredArgsConstructor
public enum CiOption implements IEnumNameValued {

    REPO_CONFIG_PATH(JacksonTypes.STRING, Defaults.ENTRY),
    REPO_GIT_DEPTH(Integer.class, Defaults.GIT_DEPTH),
    REPO_PROTECTED_REFS(list(ProtectedRef.class), List.of()),
    REPO_DEFAULT_BRANCH(String.class, Defaults.BRANCH),

    RUNNERS_SHARED_ENABLED(Boolean.class, true),

    WORKFLOW_AUTO_CANCEL(Boolean.class, false),
    WORKFLOW_BUILD_TIMEOUT(Integer.class, Defaults.BUILD_TIMEOUT),

    STORAGE_KEEP_LATEST_ARTIFACT(Boolean.class, true),
    FEATURE_AUTO_DEVOPS(Boolean.class, false),
    ;

    private static final Map<String, CiOption> MAPPING = Maps.mappingMultiKeys(
            values(),
            CiOption::name
    );

    private final JavaType javaType;
    private final Object defaultValue;

    CiOption(Class<?> clazz, Object defaultValue) {
        this(JacksonTypes.FACTORY.constructType(clazz), defaultValue);
    }

    private static JavaType list(Class<?> elementType) {
        return JacksonTypes.FACTORY.constructCollectionType(List.class, elementType);
    }

    @Nullable
    @JsonCreator
    public static CiOption creator(String key) {
        return MAPPING.get(key);
    }

    private static boolean isEmpty(@Nullable Object raw) {
        return raw == null || raw instanceof String s && s.isBlank();
    }

    @NonNull
    @SuppressWarnings("unchecked")
    private <T> T defaultValue() {
        return (T) defaultValue;
    }

    @NonNull
    public <T> T convert(@Nullable Object raw) {
        if (isEmpty(raw)) {
            return defaultValue();
        }
        T parsed = JacksonUtils.to(raw, javaType);
        return nvl(parsed, this::defaultValue);
    }

    @NonNull
    public <T> T convertAndValidate(@Nullable Object raw) {
        T result = convert(raw);
        validate(result);
        return result;
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private void validate(@Nullable Object value) {
        if (value == null) {
            return;
        }
        switch (this) {
            case REPO_GIT_DEPTH, WORKFLOW_BUILD_TIMEOUT -> {
                var v = (Integer) value;
                if (v < 0) {
                    throw new IllegalArgumentException(name() + " must be >= 0, got: " + v);
                }
            }
            case REPO_PROTECTED_REFS -> {
                var list = (List) value;
                for (int i = 0; i < list.size(); i++) {
                    var item = list.get(i);
                    if (!(item instanceof ProtectedRef)) {
                        throw new IllegalArgumentException(
                                "REPO_PROTECTED_REFS[%s] is not a ProtectedRef: %s".formatted(i, item)
                        );
                    }
                }
                ProtectedRef.validate("REPO_PROTECTED_REFS", (List<ProtectedRef>) list);
            }
            case REPO_CONFIG_PATH -> {
                var s = (String) value;
                if (s.isBlank()) {
                    throw new IllegalArgumentException("REPO_CONFIG_PATH must not be blank");
                }
            }
            case REPO_DEFAULT_BRANCH, RUNNERS_SHARED_ENABLED, WORKFLOW_AUTO_CANCEL,
                 STORAGE_KEEP_LATEST_ARTIFACT, FEATURE_AUTO_DEVOPS -> {
            }
        }
    }

    @UtilityClass
    public static class Defaults {

        public static final String BRANCH = "main";
        public static final String ENTRY = ".libci.yaml";
        public static final Integer GIT_DEPTH = 50;
        public static final Integer BUILD_TIMEOUT = 3600;
    }

}
