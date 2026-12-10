/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.test.mock;

import org.febit.lang.protocol.IResponse;
import org.springframework.beans.factory.ObjectProvider;

import static org.mockito.Mockito.mock;

public final class GenericMocks {

    private GenericMocks() {
    }

    public static <T> ObjectProvider<T> mockProvider(Class<T> beanType) {
        return mockOf(ObjectProvider.class);
    }

    public static <T> IResponse<T> mockResponse(Class<T> dataType) {
        return mockOf(IResponse.class);
    }

    @SuppressWarnings("unchecked")
    private static <T> T mockOf(Class<?> rawType) {
        return (T) mock(rawType);
    }
}
