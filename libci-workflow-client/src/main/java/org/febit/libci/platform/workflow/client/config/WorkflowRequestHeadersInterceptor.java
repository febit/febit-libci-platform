/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.client.config;

import org.slf4j.MDC;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpRequest;
import org.springframework.http.client.ClientHttpRequestExecution;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import org.springframework.http.client.ClientHttpResponse;

import org.febit.libci.platform.common.domain.operation.Actors;
import org.febit.libci.platform.common.web.ActorKeys;
import org.febit.libci.platform.common.web.RequestIdKeys;

import lombok.RequiredArgsConstructor;

import java.io.IOException;

/**
 * Adds the headers that carry request-local state: request id, actor and the internal token.
 */
@RequiredArgsConstructor(staticName = "of")
class WorkflowRequestHeadersInterceptor implements ClientHttpRequestInterceptor {

    private final WorkflowTokenProvider tokens;

    static void applyActor(HttpHeaders headers) {
        var actor = Actors.scoped();
        if (actor != null) {
            headers.set(ActorKeys.HEADER_NAME, Actors.encode(actor));
        }
    }

    @Override
    public ClientHttpResponse intercept(
            HttpRequest request, byte[] body, ClientHttpRequestExecution execution
    ) throws IOException {
        var headers = request.getHeaders();
        var requestId = MDC.get(RequestIdKeys.MDC_KEY);
        if (requestId != null) {
            headers.set(RequestIdKeys.HEADER_NAME, requestId);
        }
        applyActor(headers);
        var token = tokens.token();
        if (token != null) {
            headers.setBearerAuth(token.reveal());
        }
        return execution.execute(request, body);
    }
}
