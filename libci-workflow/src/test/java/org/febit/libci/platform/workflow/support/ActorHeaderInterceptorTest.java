/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.workflow.support;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import org.febit.libci.platform.common.domain.operation.Actor;
import org.febit.libci.platform.common.domain.operation.ActorImpl;
import org.febit.libci.platform.common.domain.operation.ActorType;
import org.febit.libci.platform.common.domain.operation.Actors;
import org.febit.libci.platform.common.web.ActorKeys;

import org.jspecify.annotations.Nullable;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;

class ActorHeaderInterceptorTest {

    private final ActorHeaderInterceptor interceptor = new ActorHeaderInterceptor();

    private static MockHttpServletRequest requestWith(@Nullable String header) {
        var request = new MockHttpServletRequest();
        if (header != null) {
            request.addHeader(ActorKeys.HEADER_NAME, header);
        }
        return request;
    }

    private void preHandle(MockHttpServletRequest request) {
        interceptor.preHandle(request, new MockHttpServletResponse(), new Object());
    }

    @Test
    void exposesDecodedActorAsRequestAttribute() {
        var request = requestWith(Actors.encode(
                new ActorImpl(ActorType.USER, "user:7", "203.0.113.7")));

        preHandle(request);

        var actor = assertInstanceOf(Actor.class, request.getAttribute(ActorKeys.REQUEST_ATTR));
        assertEquals("user:7", actor.identifier());
        // The carried IP is the client IP resolved at the trusted edge; preserve it.
        assertEquals("203.0.113.7", actor.sourceIp());
    }

    @Test
    void skipsAbsentHeader() {
        var request = requestWith(null);

        preHandle(request);

        assertNull(request.getAttribute(ActorKeys.REQUEST_ATTR));
    }

    @Test
    void skipsMalformedHeader() {
        var request = requestWith("not-base64!!");

        preHandle(request);

        assertNull(request.getAttribute(ActorKeys.REQUEST_ATTR));
    }
}
