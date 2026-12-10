/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.client.config;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpRequest;
import org.springframework.http.client.ClientHttpResponse;
import org.tabletest.junit.TableTest;

import org.febit.libci.platform.common.domain.auth.SubjectIds;
import org.febit.libci.platform.common.domain.auth.SubjectKind;
import org.febit.libci.platform.common.domain.operation.ActorImpl;
import org.febit.libci.platform.common.domain.operation.ActorType;
import org.febit.libci.platform.common.domain.operation.Actors;
import org.febit.libci.platform.common.security.SecretString;
import org.febit.libci.platform.common.web.ActorKeys;

import java.io.IOException;
import java.net.URI;
import java.time.Clock;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;

class WorkflowRequestHeadersInterceptorTest {

    @TableTest("""
            Scenario   | kind       | sid
            user       | USER       | 7
            bot        | BOT        | 8
            external   | EXTERNAL   | 4
            internal    | INTERNAL    | 5
            runner     | RUNNER     | 3
            runner job | RUNNER_JOB | 9
            git webhook | GIT_WEBHOOK | 6
            """)
    void propagatesTheScopedActorRegardlessOfKind(SubjectKind kind, long sid) {
        var scoped = new ActorImpl(ActorType.of(kind), SubjectIds.of(kind, sid), "203.0.113.7");
        var headers = new HttpHeaders();

        Actors.scope(scoped, () -> WorkflowRequestHeadersInterceptor.applyActor(headers));

        var actor = Actors.decode(headers.getFirst(ActorKeys.HEADER_NAME));
        assertNotNull(actor);
        assertEquals(SubjectIds.of(kind, sid), actor.identifier());
        assertEquals(ActorType.of(kind), actor.type());
        assertEquals("203.0.113.7", actor.sourceIp());
    }

    @Test
    void skipsWhenNotScoped() {
        var headers = new HttpHeaders();

        WorkflowRequestHeadersInterceptor.applyActor(headers);

        assertNull(headers.getFirst(ActorKeys.HEADER_NAME));
    }

    @Test
    void addsActorAndBearerToken() throws IOException {
        var interceptor = WorkflowRequestHeadersInterceptor.of(
                new WorkflowTokenProvider(Clock.systemUTC(), SecretString.of("token-1"), null)
        );
        var request = new TestRequest();
        var scoped = new ActorImpl(ActorType.USER, "user:7", "203.0.113.7");

        Actors.scope(scoped, () -> interceptor.intercept(
                request, new byte[0], (req, body) -> mock(ClientHttpResponse.class)
        ));

        assertEquals("Bearer token-1", request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION));
        var actor = Actors.decode(request.getHeaders().getFirst(ActorKeys.HEADER_NAME));
        assertNotNull(actor);
        assertEquals("user:7", actor.identifier());
        assertEquals("203.0.113.7", actor.sourceIp());
    }

    private static final class TestRequest implements HttpRequest {

        private final HttpHeaders headers = new HttpHeaders();

        @Override
        public HttpMethod getMethod() {
            return HttpMethod.POST;
        }

        @Override
        public URI getURI() {
            return URI.create("http://workflow/api/v1/wf/pipelines");
        }

        @Override
        public Map<String, Object> getAttributes() {
            return Map.of();
        }

        @Override
        public HttpHeaders getHeaders() {
            return headers;
        }
    }
}
