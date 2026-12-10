/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitea.config;

import org.febit.lang.protocol.Pagination;
import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.service.invoker.HttpRequestValues;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

class PaginationArgumentResolverTest {

    private final PaginationArgumentResolver resolver = new PaginationArgumentResolver();

    @SuppressWarnings("unused")
    interface SampleApi {
        void call(Object arg);
    }

    private static MultiValueMap<String, String> requestParamsOf(HttpRequestValues.Builder builder) {
        var params = new LinkedMultiValueMap<String, String>();
        builder.configureRequestParams(params::addAll);
        return params;
    }

    private static MethodParameter param() {
        try {
            return new MethodParameter(SampleApi.class.getMethod("call", Object.class), 0);
        } catch (NoSuchMethodException e) {
            throw new IllegalStateException(e);
        }
    }

    @Test
    void addsPageAndLimit() {
        var builder = HttpRequestValues.builder();

        assertTrue(resolver.resolve(Pagination.of(1, 10), param(), builder));

        var params = requestParamsOf(builder);
        assertEquals("1", params.getFirst("page"));
        assertEquals("10", params.getFirst("limit"));
    }

    @Test
    void addsSingleSortWithOrder() {
        var builder = HttpRequestValues.builder();
        var pagination = Pagination.builder(2, 20).desc("created_at").build();

        assertTrue(resolver.resolve(pagination, param(), builder));

        var params = requestParamsOf(builder);
        assertEquals("2", params.getFirst("page"));
        assertEquals("20", params.getFirst("limit"));
        assertEquals("created_at", params.getFirst("sort"));
        assertEquals("desc", params.getFirst("order"));
    }

    @Test
    void rejectsMultipleSorts() {
        var builder = HttpRequestValues.builder();
        var pagination = Pagination.builder(1, 10)
                .asc("a")
                .desc("b")
                .build();

        assertThrows(IllegalArgumentException.class, () -> resolver.resolve(pagination, param(), builder));
    }

    @Test
    void returnsFalseForNonPaginationArgument() {
        var builder = HttpRequestValues.builder();

        assertFalse(resolver.resolve("not-pagination", param(), builder));
        assertThat(requestParamsOf(builder)).isEmpty();
    }
}
