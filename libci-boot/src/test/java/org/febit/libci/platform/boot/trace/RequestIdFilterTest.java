/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.boot.trace;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.tabletest.junit.TableTest;

import org.febit.libci.platform.boot.config.RequestIdProps;
import org.febit.libci.platform.common.web.RequestIdKeys;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class RequestIdFilterTest {

    private static final String TRUSTED_PREFIX = "/api/v1/internal";

    private final RequestIdFilter filter = new RequestIdFilter(new RequestIdProps(List.of(TRUSTED_PREFIX)));

    private static FilterChain chainOf(Runnable action) {
        return (request, response) -> action.run();
    }

    @AfterEach
    void tearDown() {
        MDC.clear();
    }

    @TableTest("""
            Scenario      | upstream                                                               | expectKept
            simple id     | abc-123                                                                | true
            dotted id     | 6f1e.0a_3b                                                             | true
            single char   | a                                                                      | true
            empty         | ""                                                                     | false
            blank id      | " "                                                                    | false
            illegal chars | bad id!                                                                | false
            too long      | 0123456789012345678901234567890123456789012345678901234567890123456789 | false
            """)
    void resolvesOrGeneratesId(String upstream, boolean expectKept) {
        var id = RequestIds.resolveOrGenerate(upstream);

        assertThat(id).isNotBlank();
        if (expectKept) {
            assertThat(id).as("upstream=%s", upstream).isEqualTo(upstream);
        } else {
            assertThat(id).as("upstream=%s", upstream).isNotEqualTo(upstream);
        }
    }

    @Test
    void generatesIdWhenUpstreamIsMissing() {
        assertThat(RequestIds.resolveOrGenerate(null)).isNotBlank().isNotEqualTo("null");
    }

    @Test
    void generatedIdStaysWithinAcceptedShape() {
        var generated = RequestIds.resolveOrGenerate(null);

        assertEquals(generated, RequestIds.resolveOrGenerate(generated));
    }

    @TableTest("""
            Scenario                  | path                          | expectKept
            trusted path keeps id     | /api/v1/internal/probe        | true
            trusted subpath keeps id  | /api/v1/internal/nested/probe | true
            untrusted path ignores id | /api/v1/projects              | false
            untrusted prefix ignored  | /api/v1/external/health       | false
            """)
    void keepsUpstreamIdOnTrustedPath(String path, boolean expectKept) throws Exception {
        var request = new MockHttpServletRequest("GET", path);
        request.addHeader(RequestIdKeys.HEADER_NAME, "upstream-1");
        var response = new MockHttpServletResponse();

        filter.doFilter(request, response, chainOf(() -> {
        }));

        var header = response.getHeader(RequestIdKeys.HEADER_NAME);
        if (expectKept) {
            assertThat(header).as("path=%s", path).isEqualTo("upstream-1");
        } else {
            assertThat(header).as("path=%s", path).isNotBlank().isNotEqualTo("upstream-1");
        }
    }

    @Test
    void exposesIdToMdcOnlyDuringChain() throws Exception {
        var request = new MockHttpServletRequest("GET", "/api/v1/projects");
        var response = new MockHttpServletResponse();
        var duringChain = new ArrayList<String>();

        filter.doFilter(request, response, chainOf(() -> duringChain.add(MDC.get(RequestIdKeys.MDC_KEY))));

        assertThat(duringChain).containsExactly(response.getHeader(RequestIdKeys.HEADER_NAME));
        assertNull(MDC.get(RequestIdKeys.MDC_KEY));
    }

    @Test
    void reentrantDispatchReusesExistingId() throws Exception {
        var request = new MockHttpServletRequest("GET", "/api/v1/projects");
        var response = new MockHttpServletResponse();
        var duringChain = new ArrayList<String>();
        MDC.put(RequestIdKeys.MDC_KEY, "outer-id");

        filter.doFilter(request, response, chainOf(() -> duringChain.add(MDC.get(RequestIdKeys.MDC_KEY))));

        assertThat(duringChain).containsExactly("outer-id");
        assertNull(response.getHeader(RequestIdKeys.HEADER_NAME));
        assertEquals("outer-id", MDC.get(RequestIdKeys.MDC_KEY));
    }

    @Test
    void clearsMdcEvenWhenChainThrows() {
        var request = new MockHttpServletRequest("GET", "/api/v1/projects");
        var response = new MockHttpServletResponse();
        var chain = chainOf(() -> {
            throw new IllegalStateException("downstream");
        });

        try {
            filter.doFilter(request, response, chain);
        } catch (Exception ignored) {
        }

        assertNull(MDC.get(RequestIdKeys.MDC_KEY));
    }

    @Test
    void nonHttpRequestPassesThrough() throws Exception {
        var request = mock(ServletRequest.class);
        var response = mock(ServletResponse.class);
        var chain = mock(FilterChain.class);

        filter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
        assertNull(MDC.get(RequestIdKeys.MDC_KEY));
    }

    @Test
    void normalizesNullTrustedPaths() {
        assertThat(new RequestIdProps(null).trustedPathPrefixes()).isEmpty();
    }
}
