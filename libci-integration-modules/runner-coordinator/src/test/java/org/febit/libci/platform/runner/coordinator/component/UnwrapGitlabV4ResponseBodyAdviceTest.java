/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.runner.coordinator.component;

import org.febit.lang.protocol.IResponse;
import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.converter.StringHttpMessageConverter;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;

import java.net.URI;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class UnwrapGitlabV4ResponseBodyAdviceTest {

    private final UnwrapGitlabV4ResponseBodyAdvice advice = new UnwrapGitlabV4ResponseBodyAdvice();

    private static MethodParameter parameterOf(Class<?> type) {
        var parameter = mock(MethodParameter.class);
        doReturn(type).when(parameter).getParameterType();
        return parameter;
    }

    private static Class<? extends HttpMessageConverter<?>> converterType() {
        return StringHttpMessageConverter.class;
    }

    private static ServerHttpRequest requestTo(String path) {
        var request = mock(ServerHttpRequest.class);
        when(request.getURI()).thenReturn(URI.create("http://runner.local" + path));
        return request;
    }

    private Object beforeBodyWrite(Object body, String path) {
        return advice.beforeBodyWrite(body, parameterOf(Object.class), MediaType.APPLICATION_JSON,
                converterType(), requestTo(path), mock(ServerHttpResponse.class));
    }

    @Test
    void supportsOnlyIResponseReturnTypes() {
        assertTrue(advice.supports(parameterOf(IResponse.class), converterType()));
        assertFalse(advice.supports(parameterOf(String.class), converterType()));
    }

    @Test
    void unwrapsSuccessfulResponseOnGitlabV4Path() {
        var response = IResponse.ok(Map.of("id", 1));

        assertEquals(Map.of("id", 1), beforeBodyWrite(response, "/api/v4/runner/jobs/1"));
    }

    @Test
    void keepsFailedResponseBodyOnGitlabV4Path() {
        var response = IResponse.failed(404, "NOT_FOUND", "missing");

        assertSame(response, beforeBodyWrite(response, "/api/v4/runner/jobs/1"));
    }

    @Test
    void ignoresNonGitlabV4Path() {
        var response = IResponse.ok(Map.of("id", 1));

        assertSame(response, beforeBodyWrite(response, "/api/v1/jobs/1"));
    }

    @Test
    void ignoresBodyThatIsNotIResponse() {
        var body = Map.of("id", 1);

        assertSame(body, beforeBodyWrite(body, "/api/v4/runner/jobs/1"));
    }

    @Test
    void ignoresNullBody() {
        assertNull(beforeBodyWrite(null, "/api/v4/runner/jobs/1"));
    }
}
