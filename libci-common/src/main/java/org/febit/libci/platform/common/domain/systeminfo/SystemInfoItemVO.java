/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.systeminfo;

import org.springframework.util.unit.DataSize;

import org.jspecify.annotations.Nullable;

import java.time.Duration;
import java.util.Collection;
import java.util.stream.Collectors;

@lombok.Builder(
        builderClassName = "Builder"
)
public record SystemInfoItemVO(
        @lombok.NonNull String key,
        @Nullable String value,
        @lombok.NonNull SystemInfoValueType valueType,
        @lombok.NonNull Boolean sensitive,
        @lombok.NonNull Boolean present,
        @lombok.NonNull SystemInfoSource source
) {

    private static final String LIST_SEPARATOR = "\n";

    public static SystemInfoItemVO of(
            String key,
            @Nullable Object value,
            SystemInfoValueType valueType,
            SystemInfoSource source
    ) {
        return SystemInfoItemVO.builder()
                .key(key)
                .value(render(value))
                .valueType(valueType)
                .source(source)
                .sensitive(false)
                .present(value != null)
                .build();
    }

    public static SystemInfoItemVO ofSecret(String key, SystemInfoSource source) {
        return SystemInfoItemVO.builder()
                .key(key)
                .value(null)
                .valueType(SystemInfoValueType.SECRET)
                .source(source)
                .sensitive(true)
                .present(true)
                .build();
    }

    private static @Nullable String render(@Nullable Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Duration d) {
            return String.valueOf(d.toMillis());
        }
        if (value instanceof DataSize size) {
            return String.valueOf(size.toBytes());
        }
        if (value instanceof Collection<?> entries) {
            return entries.stream()
                    .map(String::valueOf)
                    .collect(Collectors.joining(LIST_SEPARATOR));
        }
        return String.valueOf(value);
    }
}
