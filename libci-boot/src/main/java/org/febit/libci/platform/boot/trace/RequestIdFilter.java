/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.febit.libci.platform.boot.trace;

import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import org.febit.libci.platform.boot.config.RequestIdProps;
import org.febit.libci.platform.common.web.RequestIdKeys;

import lombok.RequiredArgsConstructor;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * Only an inbound X-Request-ID on a trusted path is reused; anything else is generated server-side.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
@RequiredArgsConstructor
public class RequestIdFilter implements Filter {

    private final RequestIdProps props;

    @Override
    public void doFilter(
            ServletRequest request,
            ServletResponse response,
            FilterChain chain
    ) throws IOException, ServletException {
        if (!(request instanceof HttpServletRequest httpReq)
                || !(response instanceof HttpServletResponse httpResp)) {
            chain.doFilter(request, response);
            return;
        }
        if (MDC.get(RequestIdKeys.MDC_KEY) != null) {
            chain.doFilter(request, response);
            return;
        }
        var id = resolveId(httpReq);
        MDC.put(RequestIdKeys.MDC_KEY, id);
        try {
            httpResp.setHeader(RequestIdKeys.HEADER_NAME, id);
            chain.doFilter(request, response);
        } finally {
            MDC.remove(RequestIdKeys.MDC_KEY);
        }
    }

    private String resolveId(HttpServletRequest request) {
        var upstream = isTrustedPath(request.getRequestURI())
                ? request.getHeader(RequestIdKeys.HEADER_NAME)
                : null;
        return RequestIds.resolveOrGenerate(upstream);
    }

    private boolean isTrustedPath(String path) {
        for (var prefix : props.trustedPathPrefixes()) {
            if (path.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }
}
