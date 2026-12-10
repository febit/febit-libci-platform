/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.common.rest;

import org.springframework.http.HttpRequest;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.client.ClientHttpRequestExecution;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import org.springframework.http.client.ClientHttpResponse;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.time.Duration;

/**
 * Request and response bodies never reach the log.
 */
@Slf4j
@RequiredArgsConstructor(staticName = "of")
public class RestCallLogger implements ClientHttpRequestInterceptor {

    private static final long SLOW_CALL_MILLIS = 1000;

    private final String name;

    private static String pathOf(HttpRequest request) {
        return request.getURI().getRawPath();
    }

    @Nullable
    private HttpStatusCode statusOf(ClientHttpResponse response) {
        try {
            return response.getStatusCode();
        } catch (IOException e) {
            log.debug("[{}] Response status unreadable, leaving it to the caller", name, e);
            return null;
        }
    }

    @Override
    public ClientHttpResponse intercept(
            HttpRequest request,
            byte[] body,
            ClientHttpRequestExecution execution
    ) throws IOException {
        var start = System.nanoTime();
        ClientHttpResponse response;
        try {
            response = execution.execute(request, body);
        } catch (IOException e) {
            log.warn("[{}] Failed to call: transport method={} path={} elapsed={}ms",
                    name, request.getMethod(), pathOf(request), elapsedMillis(start), e);
            throw e;
        }
        var elapsed = elapsedMillis(start);
        var status = statusOf(response);
        if (status != null && status.is5xxServerError()) {
            log.warn("[{}] Failed to call: status={} method={} path={} elapsed={}ms",
                    name, status.value(), request.getMethod(), pathOf(request), elapsed);
        } else if (elapsed >= SLOW_CALL_MILLIS) {
            log.debug("[{}] Slow call: method={} path={} status={} elapsed={}ms",
                    name, request.getMethod(), pathOf(request), status == null ? "-" : status.value(), elapsed);
        }
        return response;
    }

    private static long elapsedMillis(long startNanos) {
        return Duration.ofNanos(System.nanoTime() - startNanos).toMillis();
    }
}
