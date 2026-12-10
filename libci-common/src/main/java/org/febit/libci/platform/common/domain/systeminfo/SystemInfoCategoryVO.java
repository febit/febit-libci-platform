/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.domain.systeminfo;

import org.springframework.beans.BeanWrapperImpl;
import org.springframework.util.unit.DataSize;

import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.beans.PropertyDescriptor;
import java.net.URI;
import java.net.URL;
import java.time.Duration;
import java.time.temporal.Temporal;
import java.util.List;
import java.util.stream.Stream;

@lombok.Builder(
        builderClassName = "Builder"
)
public record SystemInfoCategoryVO(
        @lombok.NonNull String key,
        @lombok.NonNull String title,
        @lombok.NonNull SystemInfoSensitivity sensitivity,
        @Nullable SystemInfoConnectivityVO connectivity,
        @lombok.NonNull List<SystemInfoItemVO> items
) {
    private static final String CLASS_PROPERTY = "class";

    @NullMarked
    public static SystemInfoCategoryVO ofInternal(String key, String title, List<SystemInfoItemVO> items) {
        return builder()
                .key(key)
                .title(title)
                .sensitivity(SystemInfoSensitivity.INTERNAL)
                .items(items)
                .build();
    }

    /**
     * {@code null} connectivity means no probe (unknown).
     */
    @NullMarked
    public static SystemInfoCategoryVO of(SystemInfoData data) {
        return of(data, null);
    }

    @NullMarked
    public static SystemInfoCategoryVO of(SystemInfoData data, @Nullable SystemInfoConnectivityVO connectivity) {
        var meta = metaOf(data.getClass());
        return builder()
                .key(meta.key())
                .title(meta.title())
                .sensitivity(meta.sensitivity())
                .connectivity(connectivity)
                .items(toItems(data).toList())
                .build();
    }

    @NullMarked
    public static SystemInfoCategoryVO ofUnavailable(Class<?> dataType) {
        var meta = metaOf(dataType);
        return builder()
                .key(meta.key())
                .title(meta.title())
                .sensitivity(meta.sensitivity())
                .connectivity(null)
                .items(List.of())
                .build();
    }

    private static Meta metaOf(Class<?> dataType) {
        var annotation = dataType.getAnnotation(SystemInfoCategory.class);
        var key = annotation != null && !annotation.key().isBlank() ? annotation.key() : dataType.getSimpleName();
        var title = annotation != null && !annotation.title().isBlank() ? annotation.title() : key;
        var sensitivity = annotation != null ? annotation.sensitivity() : SystemInfoSensitivity.INTERNAL;
        return new Meta(key, title, sensitivity);
    }

    private record Meta(String key, String title, SystemInfoSensitivity sensitivity) {
    }

    @NullMarked
    private static Stream<SystemInfoItemVO> toItems(SystemInfoData data) {
        var bw = new BeanWrapperImpl(data);
        return Stream.of(bw.getPropertyDescriptors())
                .filter(pd -> !CLASS_PROPERTY.equals(pd.getName()))
                .filter(pd -> pd.getReadMethod() != null)
                .map(pd -> toItem(bw, pd));
    }

    private static SystemInfoItemVO toItem(BeanWrapperImpl bw, PropertyDescriptor pd) {
        var meta = pd.getReadMethod().getAnnotation(SystemInfo.class);
        String key = meta != null && !meta.key().isBlank() ? meta.key() : pd.getName();
        var type = meta != null && meta.type() != SystemInfoValueType.AUTO
                ? meta.type() : resolveType(pd.getPropertyType());
        return SystemInfoItemVO.of(key, bw.getPropertyValue(pd.getName()), type, SystemInfoSource.COMPUTED);
    }

    private static SystemInfoValueType resolveType(Class<?> type) {
        if (type == String.class || type == Character.class || type == char.class) {
            return SystemInfoValueType.STRING;
        }
        if (type == boolean.class || type == Boolean.class) {
            return SystemInfoValueType.BOOLEAN;
        }
        if (type == URI.class || type == URL.class) {
            return SystemInfoValueType.URL;
        }
        if (type == Duration.class) {
            return SystemInfoValueType.DURATION;
        }
        if (type == DataSize.class) {
            return SystemInfoValueType.BYTES;
        }
        if (Temporal.class.isAssignableFrom(type)) {
            return SystemInfoValueType.DATETIME;
        }
        if (Iterable.class.isAssignableFrom(type)) {
            return SystemInfoValueType.LIST;
        }
        if (type.isArray() && type != byte[].class) {
            return SystemInfoValueType.LIST;
        }
        if (type.isPrimitive() || Number.class.isAssignableFrom(type)) {
            return SystemInfoValueType.NUMBER;
        }
        return SystemInfoValueType.STRING;
    }
}
