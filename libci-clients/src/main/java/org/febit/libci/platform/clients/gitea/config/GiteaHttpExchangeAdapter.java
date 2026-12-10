/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.clients.gitea.config;

import org.febit.lang.protocol.IResponse;
import org.febit.lang.protocol.Page;
import org.febit.lang.protocol.Pagination;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.core.ResolvableType;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.converter.HttpMessageConversionException;
import org.springframework.web.client.RestClient.RequestHeadersSpec.ConvertibleClientHttpResponse;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.support.RestClientAdapter;
import org.springframework.web.service.invoker.HttpExchangeAdapter;
import org.springframework.web.service.invoker.HttpRequestValues;

import org.febit.libci.platform.clients.gitea.GiteaClient;
import org.febit.libci.platform.clients.gitea.model.GiteaApiError;
import org.febit.libci.platform.clients.gitea.model.GiteaRepositorySearchResult;
import org.febit.libci.platform.common.web.RestClientAdapterDecorator;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.experimental.Accessors;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.util.List;

import static org.febit.libci.platform.clients.gitea.GiteaClient.HEADER_TOTAL_COUNT;

@Slf4j
@Accessors(fluent = true)
@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
public class GiteaHttpExchangeAdapter implements RestClientAdapterDecorator {

    private static final ParameterizedTypeReference<GiteaApiError> GITEA_API_ERROR_TYPE =
            new ParameterizedTypeReference<>() {
            };

    private static final ParameterizedTypeReference<GiteaRepositorySearchResult> REPOSITORY_SEARCH_RESULT_TYPE =
            new ParameterizedTypeReference<>() {
            };

    private static final String UNKNOWN_ERROR_MESSAGE = "Failed with unknown error";

    @Getter
    private final RestClientAdapter delegate;

    public static GiteaHttpExchangeAdapter wrap(HttpExchangeAdapter delegate) {
        if (!(delegate instanceof RestClientAdapter adapter)) {
            throw new IllegalArgumentException("GiteaHttpExchangeAdapter only supports RestClientAdapter, got "
                    + (delegate == null ? "null" : delegate.getClass().getName()));
        }
        return new GiteaHttpExchangeAdapter(adapter);
    }

    private static long totalCountOf(HttpHeaders headers) {
        String value = headers.getFirst(HEADER_TOTAL_COUNT);
        if (value == null) {
            return GiteaClient.TOTAL_COUNT_ABSENT;
        }
        try {
            return Long.parseLong(value.trim());
        } catch (NumberFormatException e) {
            log.warn("[Gitea] Invalid {} header: {}", HEADER_TOTAL_COUNT, value, e);
            return GiteaClient.TOTAL_COUNT_ABSENT;
        }
    }

    @Nullable
    private static Pagination paginationOf(HttpRequestValues requestValues) {
        Object value = requestValues.getAttributes()
                .get(PaginationArgumentResolver.ATTR_PAGINATION);
        return value instanceof Pagination pagination ? pagination : null;
    }

    private static HttpStatusCode readStatusCode(ConvertibleClientHttpResponse response) {
        try {
            return response.getStatusCode();
        } catch (IOException e) {
            throw new HttpMessageConversionException("Failed to read Gitea response status", e);
        }
    }

    private static String statusCodeName(HttpStatusCode status) {
        HttpStatus resolved = status instanceof HttpStatus h ? h : HttpStatus.resolve(status.value());
        return resolved != null ? resolved.name() : status.toString();
    }

    private static boolean hasNoResponseBody(HttpStatusCode status) {
        int raw = status.value();
        return raw == HttpStatus.NO_CONTENT.value() || raw == HttpStatus.RESET_CONTENT.value();
    }

    private static String errorMessage(ConvertibleClientHttpResponse response, HttpStatusCode status) {
        if (hasNoResponseBody(status)) {
            return UNKNOWN_ERROR_MESSAGE;
        }
        try {
            GiteaApiError error = response.bodyTo(GITEA_API_ERROR_TYPE);
            if (error != null && error.message() != null && !error.message().isBlank()) {
                return error.message();
            }
        } catch (RuntimeException ex) {
            log.warn("[Gitea] Failed to decode api error body", ex);
        }
        return UNKNOWN_ERROR_MESSAGE;
    }

    @Nullable
    @SuppressWarnings("unchecked")
    private static <T> T exchange(
            HttpRequestValues requestValues,
            HttpRequest request,
            ConvertibleClientHttpResponse response,
            ParameterizedTypeReference<T> bodyType
    ) {
        var responseType = ResolvableType.forType(bodyType.getType());
        var status = readStatusCode(response);
        if (responseType.resolve() != IResponse.class) {
            // Raw bodies carry no IResponse envelope, so a failed call has to fail loudly here: handing the error
            // page back as content would feed HTML to parsers expecting a file or a tarball.
            if (status.is2xxSuccessful()) {
                return response.bodyTo(bodyType);
            }
            var message = errorMessage(response, status);
            log.warn(
                    "[Gitea] Request failed: method={} uri={} status={} message={}",
                    requestValues.getHttpMethod(), request.getURI(), status.value(), message
            );
            throw new RestClientException(
                    "Gitea request failed: method=%s uri=%s status=%d message=%s".formatted(
                            requestValues.getHttpMethod(), request.getURI(), status.value(), message
                    )
            );
        }

        var code = statusCodeName(status);

        if (status.is2xxSuccessful()) {
            Object data = resolveData(requestValues, response, status, responseType.getGeneric(0));
            return (T) IResponse.ok(status.value(), code, null, data);
        }

        var message = errorMessage(response, status);
        log.warn(
                "[Gitea] Request failed: method={} uri={} status={} code={} message={}",
                requestValues.getHttpMethod(), request.getURI(), status.value(), code, message
        );
        return (T) IResponse.failed(status.value(), code, message);
    }

    @Nullable
    private static Object resolveData(
            HttpRequestValues requestValues,
            ConvertibleClientHttpResponse response,
            HttpStatusCode status,
            ResolvableType dataType
    ) {
        if (dataType.resolve() == Void.class) {
            return null;
        }
        if (hasNoResponseBody(status)) {
            return null;
        }
        if (dataType.resolve() == GiteaRepositorySearchResult.class) {
            return resolveRepositorySearch(response);
        }
        if (dataType.resolve() != Page.class) {
            return response.bodyTo(ParameterizedTypeReference.forType(dataType.getType()));
        }
        return resolvePage(requestValues, response, dataType);
    }

    @Nullable
    private static GiteaRepositorySearchResult resolveRepositorySearch(ConvertibleClientHttpResponse response) {
        var result = response.bodyTo(REPOSITORY_SEARCH_RESULT_TYPE);
        if (result == null) {
            return null;
        }
        long total = totalCountOf(response.getHeaders());
        return total < 0
                ? result
                : new GiteaRepositorySearchResult(result.data(), total);
    }

    private static Page<?> resolvePage(
            HttpRequestValues requestValues,
            ConvertibleClientHttpResponse response,
            ResolvableType dataType
    ) {
        var listType = ResolvableType.forClassWithGenerics(List.class, dataType.getGeneric(0));
        List<?> rows = response.bodyTo(ParameterizedTypeReference.forType(listType.getType()));
        if (rows == null) {
            rows = List.of();
        }
        long total = totalCountOf(response.getHeaders());
        if (total < 0) {
            total = rows.size();
        }
        var pagination = paginationOf(requestValues);
        return pagination != null
                ? Page.of(pagination, total, rows)
                : Page.of(1, rows.size(), total, rows);
    }

    @Override
    public <T> T exchangeForBody(HttpRequestValues requestValues, ParameterizedTypeReference<T> bodyType) {
        return delegate.newRequest(requestValues).exchange((req, response) ->
                exchange(requestValues, req, response, bodyType)
        );
    }
}
