/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.jooq;

import org.febit.lang.jackson.JacksonTypes;
import org.jooq.JSONB;
import org.jooq.impl.AbstractConverter;
import tools.jackson.databind.JavaType;

import org.febit.libci.core.spec.support.SpecMapper;

import org.jspecify.annotations.Nullable;

import java.lang.reflect.Array;
import java.util.List;
import java.util.Map;

public class LibciSpecConverter<V> extends AbstractConverter<JSONB, V> {

    private final JavaType beanJsonType;

    private LibciSpecConverter(Class<V> toType, JavaType beanJsonType) {
        super(JSONB.class, toType);
        this.beanJsonType = beanJsonType;
    }

    public static <V> LibciSpecConverter<Map<String, V>> forBeanMap(Class<V> beanType) {
        return forBeanMap(String.class, beanType);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    public static <K, V> LibciSpecConverter<Map<K, V>> forBeanMap(Class<K> keyType, Class<V> beanType) {
        var type = JacksonTypes.FACTORY.constructMapType(
                Map.class, keyType, beanType
        );
        return new LibciSpecConverter(Map.class, type);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    public static <V> LibciSpecConverter<List<V>> forBeanList(Class<V> beanType) {
        var type = JacksonTypes.FACTORY.constructCollectionType(
                List.class, beanType
        );
        return new LibciSpecConverter(List.class, type);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    public static <V> LibciSpecConverter<V[]> forBeanArray(Class<V> beanType) {
        var type = JacksonTypes.FACTORY.constructArrayType(beanType);
        return new LibciSpecConverter(Array.newInstance(beanType, 0).getClass(), type);
    }

    public static <V> LibciSpecConverter<V> forBean(Class<V> beanType) {
        var type = JacksonTypes.FACTORY.constructType(beanType);
        return new LibciSpecConverter<>(beanType, type);
    }

    @Nullable
    @Override
    public V from(@Nullable JSONB dbObj) {
        if (dbObj == null) {
            return null;
        }
        return SpecMapper.JACKSON.parse(dbObj.data(), beanJsonType);
    }

    @Nullable
    @Override
    public JSONB to(@Nullable V customObj) {
        if (customObj == null) {
            return null;
        }
        return JSONB.valueOf(SpecMapper.JACKSON.stringify(customObj));
    }
}
