/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.archguard;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaParameterizedType;
import com.tngtech.archunit.core.domain.JavaType;

import java.util.Arrays;
import java.util.List;

final class RuleSupport {

    private RuleSupport() {
    }

    static List<String> stringValues(Object value) {
        if (value instanceof String text) {
            return List.of(text);
        }
        if (value instanceof Object[] array) {
            return Arrays.stream(array)
                    .filter(String.class::isInstance)
                    .map(String.class::cast)
                    .toList();
        }
        return List.of();
    }

    static boolean mentionsType(JavaType type, DescribedPredicate<JavaClass> matcher) {
        var erasure = type.toErasure();
        if (matcher.test(erasure)) {
            return true;
        }
        if (erasure.isArray()) {
            return mentionsType(erasure.getComponentType(), matcher);
        }
        return type instanceof JavaParameterizedType parameterizedType
                && parameterizedType.getActualTypeArguments().stream()
                .anyMatch(argument -> mentionsType(argument, matcher));
    }

    static DescribedPredicate<JavaClass> inModule(PlatformModule module) {
        return new DescribedPredicate<>("classes in " + module) {
            @Override
            public boolean test(JavaClass javaClass) {
                return PlatformModule.resolve(javaClass.getName()).orElse(null) == module;
            }
        };
    }
}
