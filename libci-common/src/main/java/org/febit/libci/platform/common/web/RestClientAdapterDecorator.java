/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.web;

import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.support.RestClientAdapter;
import org.springframework.web.service.invoker.HttpExchangeAdapter;
import org.springframework.web.service.invoker.HttpRequestValues;

import org.jspecify.annotations.Nullable;

public interface RestClientAdapterDecorator extends HttpExchangeAdapter {

    RestClientAdapter delegate();

    @Override
    default boolean supportsRequestAttributes() {
        return delegate().supportsRequestAttributes();
    }

    @Override
    default void exchange(HttpRequestValues requestValues) {
        delegate().exchange(requestValues);
    }

    @Override
    default HttpHeaders exchangeForHeaders(HttpRequestValues requestValues) {
        return delegate().exchangeForHeaders(requestValues);
    }

    @Override
    default <T> @Nullable T exchangeForBody(HttpRequestValues requestValues, ParameterizedTypeReference<T> bodyType) {
        return delegate().exchangeForBody(requestValues, bodyType);
    }

    @Override
    default ResponseEntity<Void> exchangeForBodilessEntity(HttpRequestValues requestValues) {
        return delegate().exchangeForBodilessEntity(requestValues);
    }

    @Override
    default <T> ResponseEntity<T> exchangeForEntity(HttpRequestValues requestValues, ParameterizedTypeReference<T> bodyType) {
        return delegate().exchangeForEntity(requestValues, bodyType);
    }

}
